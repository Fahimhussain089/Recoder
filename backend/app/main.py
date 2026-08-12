import logging

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import RedirectResponse

from app.config import settings
from app.database import Base, engine
from app.openapi import setup_openapi
from app.routers import call_logs, clipboard, contacts, recordings, sms, system

logging.basicConfig(level=logging.INFO if not settings.debug else logging.DEBUG)

Base.metadata.create_all(bind=engine)

app = FastAPI(
    title=settings.app_name,
    version="1.0.0",
    description="Personal multi-device backup API with Swagger UI at /docs",
    docs_url="/docs",
    redoc_url="/redoc",
    openapi_url="/openapi.json",
    swagger_ui_parameters={
        "persistAuthorization": True,
        "displayRequestDuration": True,
        "docExpansion": "list",
        "filter": True,
    },
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

setup_openapi(app)

app.include_router(system.router)
app.include_router(contacts.router, prefix="/api/v1")
app.include_router(sms.router, prefix="/api/v1")
app.include_router(recordings.router, prefix="/api/v1")
app.include_router(clipboard.router, prefix="/api/v1")
app.include_router(call_logs.router, prefix="/api/v1")


@app.get("/", include_in_schema=False)
def root():
    """Redirect browser to Swagger UI."""
    return RedirectResponse(url="/docs")
