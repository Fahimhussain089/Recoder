from __future__ import annotations

from typing import List, Optional

from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session

from app.auth import verify_api_key
from app.database import get_db
from app.models import CallLogEntry
from app.schemas import ApiResponse, CallLogBatch, CallLogOut
from app.services.device_service import register_or_touch_device

router = APIRouter(prefix="/call-logs", tags=["Call Logs"])


@router.post(
    "/sync",
    response_model=ApiResponse[dict],
    summary="Sync call history",
    description="Replace or append call log entries from a device.",
)
def sync_call_logs(
    payload: CallLogBatch,
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    register_or_touch_device(db, payload.device_id)

    if payload.replace_all:
        db.query(CallLogEntry).filter(CallLogEntry.device_id == payload.device_id).delete()

    for item in payload.entries:
        db.add(
            CallLogEntry(
                device_id=payload.device_id,
                phone_number=item.phone_number,
                call_type=item.call_type,
                duration_sec=item.duration_sec,
                timestamp=item.timestamp,
            )
        )

    db.commit()
    return ApiResponse(
        data={"synced": len(payload.entries)},
        message=f"Synced {len(payload.entries)} call log entries",
    )


@router.get("", response_model=ApiResponse[List[CallLogOut]], summary="List call logs")
def list_call_logs(
    device_id: Optional[str] = Query(None),
    limit: int = Query(300, le=1000),
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    query = db.query(CallLogEntry).order_by(CallLogEntry.timestamp.desc())
    if device_id:
        query = query.filter(CallLogEntry.device_id == device_id)
    return ApiResponse(data=query.limit(limit).all())
