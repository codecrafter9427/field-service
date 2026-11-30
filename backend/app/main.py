"""FastAPI application entrypoint — Field Service Milestone 7."""

from __future__ import annotations

import logging
import sys
import time
import uuid

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy import text

from app.api.v1.router import api_router
from app.core.config import settings
from app.core.database import SessionLocal

logger = logging.getLogger("field_service")
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s %(levelname)s [%(name)s] %(message)s",
)


def _guard_production_secrets() -> None:
    """Hard-fail when production-like mode uses placeholder secrets."""
    env = (settings.environment or "demo").strip().lower()
    prod_like = env in {"production", "prod"} or not settings.demo_auth_enabled
    if prod_like and settings.is_placeholder_secret:
        logger.error(
            "SECRET_KEY is a placeholder while DEMO_AUTH_ENABLED=false or ENVIRONMENT=production"
        )
        sys.exit(1)
    if settings.is_placeholder_secret:
        logger.warning(
            "SECRET_KEY is a local demo placeholder — fine for demo, replace before any shared deploy"
        )


_guard_production_secrets()

app = FastAPI(
    title="Field Service API",
    version="0.7.0",
    description=(
        "Portfolio MVP Milestone 7 — security hardening, role tightening, CI/mobile release "
        "path, monitoring, and data-ops. Preserves M5/M6 sync + portal. No paid APIs."
    ),
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origins_list,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.middleware("http")
async def structured_request_log(request: Request, call_next):
    """Lightweight structured access log (no paid APM)."""
    request_id = request.headers.get("x-request-id") or str(uuid.uuid4())
    started = time.perf_counter()
    status_code = 500
    try:
        response = await call_next(request)
        status_code = response.status_code
        response.headers["X-Request-Id"] = request_id
        return response
    finally:
        duration_ms = round((time.perf_counter() - started) * 1000, 1)
        # Skip noisy health probes in access logs
        if request.url.path not in {"/health", "/health/ready"}:
            logger.info(
                "request_id=%s method=%s path=%s status=%s duration_ms=%s",
                request_id,
                request.method,
                request.url.path,
                status_code,
                duration_ms,
            )


@app.get("/health")
def health() -> dict[str, str]:
    return {
        "status": "ok",
        "service": "field-service",
        "milestone": "7",
        "ai_provider": settings.ai_provider,
    }


@app.get("/health/ready")
def health_ready() -> dict[str, str]:
    """Readiness: process up + database reachable."""
    try:
        db = SessionLocal()
        try:
            db.execute(text("SELECT 1"))
        finally:
            db.close()
    except Exception as exc:  # pragma: no cover - exercised when DB down
        logger.warning("readiness_db_failed error=%s", exc)
        from fastapi import HTTPException

        raise HTTPException(
            status_code=503,
            detail={
                "error": {
                    "code": "not_ready",
                    "message": "Database unavailable",
                    "details": None,
                }
            },
        ) from exc
    return {
        "status": "ready",
        "service": "field-service",
        "milestone": "7",
        "database": "ok",
    }


app.include_router(api_router, prefix="/api/v1")
