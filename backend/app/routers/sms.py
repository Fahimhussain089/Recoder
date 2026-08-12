from __future__ import annotations

from typing import List, Optional

from fastapi import APIRouter, Depends, Query
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.auth import verify_api_key
from app.database import get_db
from app.models import SmsLog
from app.schemas import ApiResponse, SmsBatch, SmsIn, SmsOut
from app.services.device_service import get_device_name, register_or_touch_device
from app.services.email_service import send_sms_notification

router = APIRouter(prefix="/sms", tags=["SMS"])


@router.post(
    "",
    response_model=ApiResponse[SmsOut],
    summary="Save new SMS",
    description="Save a single SMS. Sends email + PDF if SMTP is configured.",
)
def create_sms(
    device_id: str = Query(..., examples=["phone-1"]),
    payload: SmsIn = ...,
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    register_or_touch_device(db, device_id)
    sms = SmsLog(
        device_id=device_id,
        sender=payload.sender,
        message=payload.message,
        timestamp=payload.timestamp,
    )
    db.add(sms)
    try:
        db.commit()
        db.refresh(sms)
    except IntegrityError:
        db.rollback()
        existing = (
            db.query(SmsLog)
            .filter(
                SmsLog.device_id == device_id,
                SmsLog.sender == payload.sender,
                SmsLog.timestamp == payload.timestamp,
            )
            .first()
        )
        return ApiResponse(message="Duplicate SMS skipped", data=existing)

    if send_sms_notification(sms, get_device_name(db, device_id)):
        sms.emailed = True
        db.commit()
        db.refresh(sms)

    return ApiResponse(message="SMS saved", data=sms)


@router.post("/batch", response_model=ApiResponse[dict], summary="Bulk sync SMS")
def batch_sms(
    payload: SmsBatch,
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    register_or_touch_device(db, payload.device_id)
    inserted = 0
    emailed = 0
    skipped = 0
    device_name = get_device_name(db, payload.device_id)

    for item in payload.messages:
        exists = (
            db.query(SmsLog)
            .filter(
                SmsLog.device_id == payload.device_id,
                SmsLog.sender == item.sender,
                SmsLog.timestamp == item.timestamp,
            )
            .first()
        )
        if exists:
            skipped += 1
            continue

        sms = SmsLog(
            device_id=payload.device_id,
            sender=item.sender,
            message=item.message,
            timestamp=item.timestamp,
        )
        db.add(sms)
        db.flush()
        inserted += 1
        if send_sms_notification(sms, device_name):
            sms.emailed = True
            emailed += 1

    db.commit()
    return ApiResponse(
        data={"inserted": inserted, "emailed": emailed, "skipped": skipped},
        message=f"Processed {len(payload.messages)} SMS",
    )


@router.get("", response_model=ApiResponse[List[SmsOut]], summary="List SMS logs")
def list_sms(
    device_id: Optional[str] = Query(None),
    limit: int = Query(100, le=1000),
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    query = db.query(SmsLog).order_by(SmsLog.timestamp.desc())
    if device_id:
        query = query.filter(SmsLog.device_id == device_id)
    return ApiResponse(data=query.limit(limit).all())
