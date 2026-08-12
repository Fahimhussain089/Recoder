from __future__ import annotations

from typing import List, Optional

from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session

from app.auth import verify_api_key
from app.database import get_db
from app.models import Contact
from app.schemas import ApiResponse, ContactBatch, ContactOut
from app.services.device_service import register_or_touch_device

router = APIRouter(prefix="/contacts", tags=["Contacts"])


@router.post(
    "/sync",
    response_model=ApiResponse[dict],
    summary="Bulk sync contacts",
    description="Upload contacts from a device. Uses `local_id` for upsert per device.",
)
def sync_contacts(
    payload: ContactBatch,
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    register_or_touch_device(db, payload.device_id)
    inserted = 0
    updated = 0

    for item in payload.contacts:
        existing = (
            db.query(Contact)
            .filter(Contact.device_id == payload.device_id, Contact.local_id == item.local_id)
            .first()
        )
        if existing:
            existing.name = item.name
            existing.phone_number = item.phone_number
            existing.synced_at = item.synced_at
            updated += 1
        else:
            db.add(
                Contact(
                    device_id=payload.device_id,
                    local_id=item.local_id,
                    name=item.name,
                    phone_number=item.phone_number,
                    synced_at=item.synced_at,
                )
            )
            inserted += 1

    db.commit()
    return ApiResponse(
        data={"inserted": inserted, "updated": updated, "total": len(payload.contacts)},
        message=f"Synced {len(payload.contacts)} contacts",
    )


@router.get("", response_model=ApiResponse[List[ContactOut]], summary="List contacts")
def list_contacts(
    device_id: Optional[str] = Query(None, description="Filter by device_id"),
    limit: int = Query(500, le=2000),
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    query = db.query(Contact).order_by(Contact.name.asc())
    if device_id:
        query = query.filter(Contact.device_id == device_id)
    return ApiResponse(data=query.limit(limit).all())
