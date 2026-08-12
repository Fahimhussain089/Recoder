from __future__ import annotations

from datetime import datetime
from typing import Optional

from sqlalchemy.orm import Session

from app.models import Device


def register_or_touch_device(db: Session, device_id: str, name: Optional[str] = None) -> Device:
    device = db.query(Device).filter(Device.device_id == device_id).first()
    if device:
        device.last_seen = datetime.utcnow()
        if name:
            device.name = name
    else:
        device = Device(device_id=device_id, name=name or "My Phone")
        db.add(device)
    db.commit()
    db.refresh(device)
    return device


def get_device_name(db: Session, device_id: str) -> str:
    device = db.query(Device).filter(Device.device_id == device_id).first()
    return device.name if device else device_id
