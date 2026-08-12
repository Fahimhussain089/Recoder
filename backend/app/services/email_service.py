import logging
import smtplib
from datetime import datetime
from email.mime.application import MIMEApplication
from email.mime.multipart import MIMEMultipart
from email.mime.text import MIMEText
from io import BytesIO

from reportlab.lib.pagesizes import A4
from reportlab.pdfgen import canvas

from app.config import settings
from app.models import SmsLog

logger = logging.getLogger(__name__)


def _format_timestamp(ts_ms: int) -> str:
    return datetime.fromtimestamp(ts_ms / 1000).strftime("%Y-%m-%d %H:%M:%S")


def _build_sms_pdf(sms: SmsLog, device_name: str) -> bytes:
    buffer = BytesIO()
    pdf = canvas.Canvas(buffer, pagesize=A4)
    width, height = A4
    y = height - 40

    pdf.setFont("Helvetica-Bold", 14)
    pdf.drawString(40, y, "New SMS — Personal Backup")
    y -= 24
    pdf.setFont("Helvetica", 11)
    pdf.drawString(40, y, f"Device: {device_name}")
    y -= 18
    pdf.drawString(40, y, f"From: {sms.sender}")
    y -= 18
    pdf.drawString(40, y, f"Time: {_format_timestamp(sms.timestamp)}")
    y -= 24
    pdf.setFont("Helvetica-Bold", 11)
    pdf.drawString(40, y, "Message:")
    y -= 18
    pdf.setFont("Helvetica", 10)
    text = pdf.beginText(40, y)
    text.setLeading(14)
    for line in sms.message.splitlines() or [sms.message]:
        while len(line) > 90:
            text.textLine(line[:90])
            line = line[90:]
        text.textLine(line)
    pdf.drawText(text)
    pdf.showPage()
    pdf.save()
    buffer.seek(0)
    return buffer.read()


def send_sms_notification(sms: SmsLog, device_name: str) -> bool:
    if not settings.email_on_sms:
        return False
    if not settings.smtp_user or not settings.email_to:
        logger.warning("Email not configured — skipping SMS notification")
        return False

    subject = f"[Backup] SMS from {sms.sender} ({device_name})"
    html_body = f"""
    <html><body style="font-family: Arial, sans-serif;">
      <h2>New SMS Received</h2>
      <p><b>Device:</b> {device_name}</p>
      <p><b>From:</b> {sms.sender}</p>
      <p><b>Time:</b> {_format_timestamp(sms.timestamp)}</p>
      <p><b>Message:</b></p>
      <pre style="background:#f4f4f4;padding:12px;">{sms.message}</pre>
    </body></html>
    """

    msg = MIMEMultipart()
    msg["Subject"] = subject
    msg["From"] = settings.email_from or settings.smtp_user
    msg["To"] = settings.email_to
    msg.attach(MIMEText(html_body, "html", "utf-8"))

    pdf_bytes = _build_sms_pdf(sms, device_name)
    attachment = MIMEApplication(pdf_bytes, _subtype="pdf")
    attachment.add_header(
        "Content-Disposition",
        "attachment",
        filename=f"sms_{sms.id}_{sms.sender.replace('+', '')}.pdf",
    )
    msg.attach(attachment)

    try:
        with smtplib.SMTP(settings.smtp_host, settings.smtp_port, timeout=30) as server:
            server.starttls()
            server.login(settings.smtp_user, settings.smtp_password)
            server.send_message(msg)
        return True
    except Exception:
        logger.exception("Failed to send SMS email for id=%s", sms.id)
        return False
