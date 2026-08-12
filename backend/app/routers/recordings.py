from __future__ import annotations

import shutil
from pathlib import Path
from typing import List, Optional

from fastapi import APIRouter, Depends, File, Form, Query, UploadFile

from sqlalchemy.orm import Session

from app.auth import verify_api_key
from app.config import UPLOADS_DIR
from app.database import get_db
from app.models import CallRecording
from app.schemas import ApiResponse, CallRecordingIn, CallRecordingOut
from app.services.device_service import register_or_touch_device

router = APIRouter(prefix="/recordings", tags=["Call Recordings"])


@router.post(
    "/upload",
    response_model=ApiResponse[CallRecordingOut],
    summary="Upload call recording file",
)
async def upload_recording(
    device_id: str = Form(..., examples=["phone-1"]),
    phone_number: Optional[str] = Form(None),
    contact_name: Optional[str] = Form(None),
    duration_ms: int = Form(...),
    audio_source: str = Form(...),
    trigger_type: str = Form(...),
    timestamp: int = Form(...),
    file: UploadFile = File(..., description="Audio file (wav/mp3)"),
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    register_or_touch_device(db, device_id)
    device_dir = UPLOADS_DIR / device_id
    device_dir.mkdir(parents=True, exist_ok=True)

    suffix = Path(file.filename or "recording.wav").suffix or ".wav"
    dest = device_dir / f"{timestamp}_{duration_ms}{suffix}"

    with dest.open("wb") as out:
        shutil.copyfileobj(file.file, out)

    recording = CallRecording(
        device_id=device_id,
        file_path=str(dest),
        phone_number=phone_number,
        contact_name=contact_name,
        duration_ms=duration_ms,
        audio_source=audio_source,
        trigger_type=trigger_type,
        timestamp=timestamp,
    )
    db.add(recording)
    db.commit()
    db.refresh(recording)
    return ApiResponse(message="Recording uploaded", data=recording)


@router.post("", response_model=ApiResponse[CallRecordingOut], summary="Save recording metadata only")
def create_recording_metadata(
    device_id: str = Query(..., examples=["phone-1"]),
    payload: CallRecordingIn = ...,
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    register_or_touch_device(db, device_id)
    recording = CallRecording(
        device_id=device_id,
        file_path=payload.audio_source,
        phone_number=payload.phone_number,
        contact_name=payload.contact_name,
        duration_ms=payload.duration_ms,
        audio_source=payload.audio_source,
        trigger_type=payload.trigger_type,
        timestamp=payload.timestamp,
    )
    db.add(recording)
    db.commit()
    db.refresh(recording)
    return ApiResponse(data=recording)


@router.get("", response_model=ApiResponse[List[CallRecordingOut]], summary="List recordings")
def list_recordings(
    device_id: Optional[str] = Query(None),
    limit: int = Query(100, le=500),
    db: Session = Depends(get_db),
    _: str = Depends(verify_api_key),
):
    query = db.query(CallRecording).order_by(CallRecording.timestamp.desc())
    if device_id:
        query = query.filter(CallRecording.device_id == device_id)
    return ApiResponse(data=query.limit(limit).all())
