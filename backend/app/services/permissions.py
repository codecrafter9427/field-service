"""Role / assignment helpers for M7 technician hardening."""

from __future__ import annotations

from uuid import UUID

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.api.errors import api_error, not_found
from app.models import User, WorkOrder, WorkOrderAssignment
from app.models.enums import UserRole
from starlette import status


def is_technician(user: User) -> bool:
    return user.role.lower() == UserRole.TECHNICIAN.value


def is_dispatcher_or_admin(user: User) -> bool:
    return user.role.lower() in {
        UserRole.ADMIN.value,
        UserRole.DISPATCHER.value,
    }


def require_dispatcher_or_admin(user: User) -> None:
    if not is_dispatcher_or_admin(user):
        raise api_error(
            status.HTTP_403_FORBIDDEN,
            "forbidden_role",
            "Insufficient role for this action",
            details={"required_roles": ["admin", "dispatcher"]},
        )


def latest_assignment(db: Session, work_order_id: UUID) -> WorkOrderAssignment | None:
    return db.scalar(
        select(WorkOrderAssignment)
        .where(WorkOrderAssignment.work_order_id == work_order_id)
        .order_by(WorkOrderAssignment.assigned_at.desc())
        .limit(1)
    )


def is_assigned_technician(db: Session, user: User, work_order_id: UUID) -> bool:
    assignment = latest_assignment(db, work_order_id)
    return assignment is not None and assignment.technician_id == user.id


def assigned_work_order_ids(db: Session, user: User) -> set[UUID]:
    """Work orders whose latest assignment is this technician."""
    rows = db.scalars(
        select(WorkOrderAssignment)
        .where(WorkOrderAssignment.organization_id == user.organization_id)
        .order_by(
            WorkOrderAssignment.work_order_id,
            WorkOrderAssignment.assigned_at.desc(),
        )
    ).all()
    latest_by_wo: dict[UUID, UUID] = {}
    for row in rows:
        if row.work_order_id not in latest_by_wo:
            latest_by_wo[row.work_order_id] = row.technician_id
    return {wo_id for wo_id, tech_id in latest_by_wo.items() if tech_id == user.id}


def require_work_order_access(
    db: Session, user: User, work_order: WorkOrder, *, mutate: bool = False
) -> None:
    """Dispatchers/admins: full org access. Technicians: assigned jobs only."""
    if is_dispatcher_or_admin(user):
        return
    if is_technician(user):
        if not is_assigned_technician(db, user, work_order.id):
            raise not_found("Work order")
        return
    raise api_error(
        status.HTTP_403_FORBIDDEN,
        "forbidden_role",
        "Insufficient role for this action",
    )


def tech_allowed_update_fields() -> frozenset[str]:
    """Fields a technician may PATCH on an assigned work order."""
    return frozenset({"status", "base_updated_at"})


def redact_financial_for_user(user: User, estimate_amount, labor_rate):
    if is_technician(user):
        return None, None
    return estimate_amount, labor_rate
