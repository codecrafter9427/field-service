"""M7 — technician permission matrix + agenda self-only + financial redaction."""

from __future__ import annotations

from datetime import UTC, datetime, timedelta
from uuid import UUID

from fastapi.testclient import TestClient

TECH_ID = UUID("00000000-0000-4000-8000-000000000002")
TECH2_ID = UUID("00000000-0000-4000-8000-000000000003")


def _auth(token: str) -> dict[str, str]:
    return {"Authorization": f"Bearer {token}"}


def test_tech_list_only_assigned_jobs(client: TestClient, tech_token: str, dispatcher_token: str):
    tech_list = client.get("/api/v1/work-orders", headers=_auth(tech_token))
    assert tech_list.status_code == 200, tech_list.text
    tech_items = tech_list.json()["items"]
    assert tech_list.json()["meta"]["total"] >= 1
    assert all(item.get("technician_id") == str(TECH_ID) for item in tech_items)
    # Rates redacted for technicians
    assert all(item.get("estimate_amount") is None for item in tech_items)
    assert all(item.get("labor_rate") is None for item in tech_items)

    staff = client.get("/api/v1/work-orders", headers=_auth(dispatcher_token))
    assert staff.status_code == 200
    assert staff.json()["meta"]["total"] > tech_list.json()["meta"]["total"]


def test_tech_cannot_view_unassigned_work_order(
    client: TestClient, tech_token: str, dispatcher_token: str
):
    # Create unassigned draft
    customers = client.get("/api/v1/customers", headers=_auth(dispatcher_token))
    customer_id = customers.json()["items"][0]["id"]
    start = datetime.now(tz=UTC) + timedelta(days=120)
    created = client.post(
        "/api/v1/work-orders",
        headers=_auth(dispatcher_token),
        json={
            "customer_id": customer_id,
            "title": "M7 unassigned for tech deny",
            "status": "draft",
            "scheduled_start": start.isoformat(),
            "scheduled_end": (start + timedelta(hours=1)).isoformat(),
            "estimate_amount": "999.00",
            "labor_rate": "150.00",
        },
    )
    assert created.status_code == 201, created.text
    wo_id = created.json()["id"]

    denied = client.get(f"/api/v1/work-orders/{wo_id}", headers=_auth(tech_token))
    assert denied.status_code == 404

    # Tech cannot create WOs
    create_denied = client.post(
        "/api/v1/work-orders",
        headers=_auth(tech_token),
        json={"customer_id": customer_id, "title": "tech create"},
    )
    assert create_denied.status_code == 403


def test_tech_agenda_self_only(client: TestClient, tech_token: str):
    ok = client.get("/api/v1/assignments/agenda", headers=_auth(tech_token))
    assert ok.status_code == 200
    assert all(a["technician_id"] == str(TECH_ID) for a in ok.json())

    other = client.get(
        "/api/v1/assignments/agenda",
        headers=_auth(tech_token),
        params={"technician_id": str(TECH2_ID)},
    )
    assert other.status_code == 403
    assert other.json()["detail"]["error"]["code"] == "forbidden_agenda"


def test_tech_blocked_from_reports_and_customer_mutate(
    client: TestClient, tech_token: str, dispatcher_token: str
):
    reports = client.get("/api/v1/reports/service", headers=_auth(tech_token))
    assert reports.status_code == 403

    customers = client.get("/api/v1/customers", headers=_auth(dispatcher_token))
    customer_id = customers.json()["items"][0]["id"]
    create = client.post(
        "/api/v1/customers",
        headers=_auth(tech_token),
        json={"name": "Tech Should Not Create"},
    )
    assert create.status_code == 403

    patch = client.patch(
        f"/api/v1/customers/{customer_id}",
        headers=_auth(tech_token),
        json={"notes": "nope"},
    )
    assert patch.status_code == 403


def test_tech_can_update_status_on_assigned(
    client: TestClient, tech_token: str, dispatcher_token: str
):
    agenda = client.get("/api/v1/assignments/agenda", headers=_auth(tech_token))
    assert agenda.status_code == 200
    assert agenda.json(), "seed should assign jobs to tech@demo.local"
    wo_id = agenda.json()[0]["work_order_id"]

    detail = client.get(f"/api/v1/work-orders/{wo_id}", headers=_auth(tech_token))
    assert detail.status_code == 200, detail.text
    assert detail.json()["estimate_amount"] is None
    base = detail.json()["updated_at"]

    # Forbidden financial / schedule fields
    bad = client.patch(
        f"/api/v1/work-orders/{wo_id}",
        headers=_auth(tech_token),
        json={"labor_rate": "1.00", "base_updated_at": base},
    )
    assert bad.status_code == 400
    assert bad.json()["detail"]["error"]["code"] == "forbidden_fields"

    ok = client.patch(
        f"/api/v1/work-orders/{wo_id}",
        headers=_auth(tech_token),
        json={"status": "en_route", "base_updated_at": base},
    )
    assert ok.status_code == 200, ok.text
    assert ok.json()["status"] == "en_route"

    # Restore via dispatcher for other suites sharing seed state
    restored = client.patch(
        f"/api/v1/work-orders/{wo_id}",
        headers=_auth(dispatcher_token),
        json={
            "status": detail.json()["status"],
            "base_updated_at": ok.json()["updated_at"],
        },
    )
    assert restored.status_code == 200, restored.text
