"""M7 — offline sync contract exercised with technician bearer token."""

from __future__ import annotations

from datetime import UTC, datetime, timedelta
from uuid import uuid4

from fastapi.testclient import TestClient


def _auth(token: str) -> dict[str, str]:
    return {"Authorization": f"Bearer {token}"}


def _assigned_wo(client: TestClient, tech_token: str) -> dict:
    agenda = client.get("/api/v1/assignments/agenda", headers=_auth(tech_token))
    assert agenda.status_code == 200, agenda.text
    assert agenda.json(), "expected seeded assignments for tech@demo.local"
    wo_id = agenda.json()[0]["work_order_id"]
    detail = client.get(f"/api/v1/work-orders/{wo_id}", headers=_auth(tech_token))
    assert detail.status_code == 200, detail.text
    return detail.json()


def test_tech_note_idempotent_replay(client: TestClient, tech_token: str):
    wo = _assigned_wo(client, tech_token)
    op_id = str(uuid4())
    payload = {
        "note": "M7 tech offline note",
        "client_operation_id": op_id,
        "client_occurred_at": datetime.now(tz=UTC).isoformat(),
    }
    first = client.post(
        f"/api/v1/work-orders/{wo['id']}/notes",
        headers=_auth(tech_token),
        json=payload,
    )
    assert first.status_code == 201, first.text
    second = client.post(
        f"/api/v1/work-orders/{wo['id']}/notes",
        headers=_auth(tech_token),
        json=payload,
    )
    assert second.status_code == 200, second.text
    assert second.json()["id"] == first.json()["id"]


def test_tech_status_conflict_path(client: TestClient, tech_token: str, dispatcher_token: str):
    wo = _assigned_wo(client, tech_token)
    wo_id = wo["id"]
    base = wo["updated_at"]

    # Dispatcher changes status first (stale base for tech)
    staff = client.patch(
        f"/api/v1/work-orders/{wo_id}",
        headers=_auth(dispatcher_token),
        json={"status": "in_progress", "base_updated_at": base},
    )
    assert staff.status_code == 200, staff.text
    server_updated = staff.json()["updated_at"]

    conflict = client.patch(
        f"/api/v1/work-orders/{wo_id}",
        headers=_auth(tech_token),
        json={"status": "en_route", "base_updated_at": base},
    )
    assert conflict.status_code == 409, conflict.text
    err = conflict.json()["detail"]["error"]
    assert err["code"] == "conflict"
    assert err["details"]["server"]["estimate_amount"] is None  # redacted for tech

    resolve = client.patch(
        f"/api/v1/work-orders/{wo_id}",
        headers=_auth(tech_token),
        json={"status": "en_route", "base_updated_at": server_updated},
    )
    assert resolve.status_code == 200, resolve.text


def test_tech_checklist_conflict(client: TestClient, tech_token: str):
    wo = _assigned_wo(client, tech_token)
    checklist = client.post(
        "/api/v1/checklists",
        headers=_auth(tech_token),
        json={
            "work_order_id": wo["id"],
            "name": "M7 Tech Arrival",
            "items": ["Verify PPE"],
        },
    )
    assert checklist.status_code == 201, checklist.text
    item = checklist.json()["items"][0]
    base = item["updated_at"]

    first = client.patch(
        f"/api/v1/checklists/items/{item['id']}",
        headers=_auth(tech_token),
        json={"is_completed": True, "base_updated_at": base},
    )
    assert first.status_code == 200, first.text
    new_base = first.json()["updated_at"]

    stale = client.patch(
        f"/api/v1/checklists/items/{item['id']}",
        headers=_auth(tech_token),
        json={"is_completed": False, "base_updated_at": base},
    )
    assert stale.status_code == 409, stale.text

    ok = client.patch(
        f"/api/v1/checklists/items/{item['id']}",
        headers=_auth(tech_token),
        json={"is_completed": False, "base_updated_at": new_base},
    )
    assert ok.status_code == 200, ok.text


def test_tech_cannot_sync_unassigned_job(
    client: TestClient, tech_token: str, dispatcher_token: str
):
    customers = client.get("/api/v1/customers", headers=_auth(dispatcher_token))
    customer_id = customers.json()["items"][0]["id"]
    start = datetime.now(tz=UTC) + timedelta(days=200)
    created = client.post(
        "/api/v1/work-orders",
        headers=_auth(dispatcher_token),
        json={
            "customer_id": customer_id,
            "title": "M7 unassigned sync deny",
            "status": "draft",
            "scheduled_start": start.isoformat(),
            "scheduled_end": (start + timedelta(hours=1)).isoformat(),
        },
    )
    assert created.status_code == 201, created.text
    wo_id = created.json()["id"]
    note = client.post(
        f"/api/v1/work-orders/{wo_id}/notes",
        headers=_auth(tech_token),
        json={"note": "should fail"},
    )
    assert note.status_code == 404
