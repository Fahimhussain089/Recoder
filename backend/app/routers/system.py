from __future__ import annotations

from typing import List

from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.auth import verify_api_key
from app.database import get_db
from app.models import (
    CallLogEntry,
    CallRecording,
    ClipboardLog,
    Contact,
    Device,
    SmsLog,
)
from app.schemas import ApiResponse, DeviceOut, DeviceRegister, StatsOut
from app.services.device_service import register_or_touch_device

router = APIRouter(tags=["System"])


@router.get(
    "/health",
    summary="Health check",
    description="No authentication required.",
)
def health():
    return {"status": "ok", "service": "personal-backup-api", "docs": "/docs"}


@router.post(
    "/devices/register",
    response_model=ApiResponse[DeviceOut],
    summary="Register a phone",
    description="Register or update device (phone-1, phone-2, phone-3).",
)
def register_device(
    payload: DeviceRegister,
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    device = register_or_touch_device(db, payload.device_id, payload.name)
    return ApiResponse(message="Device registered", data=device)


@router.get("/devices", response_model=ApiResponse[List[DeviceOut]], summary="List devices")
def list_devices(
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    devices = db.query(Device).order_by(Device.last_seen.desc()).all()
    return ApiResponse(data=devices)


@router.get("/stats", response_model=ApiResponse[StatsOut], summary="Dashboard stats")
def stats(
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    return ApiResponse(
        data=StatsOut(
            devices=db.query(Device).count(),
            contacts=db.query(Contact).count(),
            sms_logs=db.query(SmsLog).count(),
            call_recordings=db.query(CallRecording).count(),
            clipboard_logs=db.query(ClipboardLog).count(),
            call_logs=db.query(CallLogEntry).count(),
        )
    )
