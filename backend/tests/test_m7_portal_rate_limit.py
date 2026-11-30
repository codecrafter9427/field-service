"""M7 — public portal rate limit + X-Forwarded-For hygiene."""

from __future__ import annotations

from app.core.rate_limit import reset_rate_limits
from scripts.seed import DEMO_PORTAL_RAW_TOKEN


def test_portal_rate_limit_429(client, monkeypatch):
    from app.core import config as config_mod

    reset_rate_limits()
    monkeypatch.setattr(config_mod.settings, "rate_limit_portal_per_minute", 3)
    limited = False
    for _ in range(8):
        res = client.get(
            "/api/v1/public/job-status",
            params={"token": DEMO_PORTAL_RAW_TOKEN},
        )
        if res.status_code == 429:
            limited = True
            assert res.json()["detail"]["error"]["code"] == "rate_limited"
            break
    assert limited
    reset_rate_limits()


def test_xff_ignored_by_default(client, monkeypatch):
    """Spoofed X-Forwarded-For must not create separate rate-limit buckets."""
    from app.core import config as config_mod
    from app.core import rate_limit as rl

    reset_rate_limits()
    monkeypatch.setattr(config_mod.settings, "rate_limit_portal_per_minute", 2)
    monkeypatch.setattr(config_mod.settings, "trust_x_forwarded_for", False)

    # Two different spoofed XFF values should still share the real client bucket
    for i, xff in enumerate(("10.0.0.1", "10.0.0.2", "10.0.0.3")):
        res = client.get(
            "/api/v1/public/job-status",
            params={"token": DEMO_PORTAL_RAW_TOKEN},
            headers={"X-Forwarded-For": xff},
        )
        if i < 2:
            assert res.status_code == 200, res.text
        else:
            assert res.status_code == 429, res.text
    reset_rate_limits()
    assert rl.client_ip  # smoke: helper still importable
