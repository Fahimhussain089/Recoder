from __future__ import annotations

from typing import List, Optional

from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session

from app.auth import verify_api_key
from app.database import get_db
from app.models import ClipboardLog
from app.schemas import ApiResponse, ClipboardBatch, ClipboardIn, ClipboardOut
from app.services.device_service import register_or_touch_device

router = APIRouter(prefix="/clipboard", tags=["Clipboard"])


@router.post("", response_model=ApiResponse[ClipboardOut], summary="Save clipboard entry")
def create_clipboard(
    device_id: str = Query(..., examples=["phone-1"]),
    payload: ClipboardIn = ...,
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    register_or_touch_device(db, device_id)
    entry = ClipboardLog(
        device_id=device_id,
        content=payload.content,
        timestamp=payload.timestamp,
    )
    db.add(entry)
    db.commit()
    db.refresh(entry)
    return ApiResponse(data=entry)


@router.post("/batch", response_model=ApiResponse[dict], summary="Bulk sync clipboard")
def batch_clipboard(
    payload: ClipboardBatch,
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    register_or_touch_device(db, payload.device_id)
    for item in payload.entries:
        db.add(
            ClipboardLog(
                device_id=payload.device_id,
                content=item.content,
                timestamp=item.timestamp,
            )
        )
    db.commit()
    return ApiResponse(
        data={"inserted": len(payload.entries)},
        message=f"Saved {len(payload.entries)} clipboard entries",
    )


@router.get("", response_model=ApiResponse[List[ClipboardOut]], summary="List clipboard logs")
def list_clipboard(
    device_id: Optional[str] = Query(None),
    limit: int = Query(200, le=1000),
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    query = db.query(ClipboardLog).order_by(ClipboardLog.timestamp.desc())
    if device_id:
        query = query.filter(ClipboardLog.device_id == device_id)
    return ApiResponse(data=query.limit(limit).all())
