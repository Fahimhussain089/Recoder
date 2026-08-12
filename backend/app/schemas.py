from __future__ import annotations

from datetime import datetime
from typing import Generic, List, Optional, TypeVar

from pydantic import BaseModel, Field

T = TypeVar("T")


class ApiResponse(BaseModel, Generic[T]):
    success: bool = True
    message: str = "OK"
    data: Optional[T] = None


class DeviceRegister(BaseModel):
    device_id: str = Field(..., min_length=4, max_length=64, examples=["phone-1"])
    name: str = Field(default="My Phone", max_length=128, examples=["Samsung A54"])


class DeviceOut(BaseModel):
    id: int
    device_id: str
    name: str
    last_seen: Optional[datetime] = None
    created_at: datetime

    model_config = {"from_attributes": True}


class ContactIn(BaseModel):
    local_id: int = 0
    name: str
    phone_number: str
    synced_at: int


class ContactBatch(BaseModel):
    device_id: str = Field(..., examples=["phone-1"])
    contacts: List[ContactIn]


class ContactOut(BaseModel):
    id: int
    device_id: str
    local_id: int
    name: str
    phone_number: str
    synced_at: int
    created_at: datetime

    model_config = {"from_attributes": True}


class SmsIn(BaseModel):
    sender: str = Field(..., examples=["+919876543210"])
    message: str = Field(..., examples=["Hello from backup"])
    timestamp: int = Field(..., examples=[1734000000000])


class SmsBatch(BaseModel):
    device_id: str
    messages: List[SmsIn]


class SmsOut(BaseModel):
    id: int
    device_id: str
    sender: str
    message: str
    timestamp: int
    emailed: bool
    created_at: datetime

    model_config = {"from_attributes": True}


class CallRecordingIn(BaseModel):
    phone_number: Optional[str] = None
    contact_name: Optional[str] = None
    duration_ms: int
    audio_source: str
    trigger_type: str
    timestamp: int


class CallRecordingOut(BaseModel):
    id: int
    device_id: str
    file_path: str
    phone_number: Optional[str] = None
    contact_name: Optional[str] = None
    duration_ms: int
    audio_source: str
    trigger_type: str
    timestamp: int
    created_at: datetime

    model_config = {"from_attributes": True}


class ClipboardIn(BaseModel):
    content: str
    timestamp: int


class ClipboardBatch(BaseModel):
    device_id: str
    entries: List[ClipboardIn]


class ClipboardOut(BaseModel):
    id: int
    device_id: str
    content: str
    timestamp: int
    created_at: datetime

    model_config = {"from_attributes": True}


class CallLogIn(BaseModel):
    phone_number: str
    call_type: str
    duration_sec: int
    timestamp: int


class CallLogBatch(BaseModel):
    device_id: str
    replace_all: bool = True
    entries: List[CallLogIn]


class CallLogOut(BaseModel):
    id: int
    device_id: str
    phone_number: str
    call_type: str
    duration_sec: int
    timestamp: int
    created_at: datetime

    model_config = {"from_attributes": True}


class StatsOut(BaseModel):
    devices: int
    contacts: int
    sms_logs: int
    call_recordings: int
    clipboard_logs: int
    call_logs: int
