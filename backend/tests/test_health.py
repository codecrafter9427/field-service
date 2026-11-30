"""Health endpoint smoke test."""


def test_health_ok(client):
    res = client.get("/health")
    assert res.status_code == 200
    body = res.json()
    assert body["status"] == "ok"
    assert body["service"] == "field-service"
    assert body["milestone"] == "7"


def test_health_ready(client):
    res = client.get("/health/ready")
    assert res.status_code == 200
    body = res.json()
    assert body["status"] == "ready"
    assert body["database"] == "ok"
    assert body["milestone"] == "7"


def test_request_id_header(client):
    res = client.get("/api/v1/auth/me")
    assert "x-request-id" in {k.lower() for k in res.headers.keys()}
