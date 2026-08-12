"""OpenAPI / Swagger UI configuration."""

from fastapi import FastAPI
from fastapi.openapi.utils import get_openapi

from app.config import settings

OPENAPI_TAGS = [
    {
        "name": "System",
        "description": "Health check, device registration, and dashboard stats.",
    },
    {
        "name": "Contacts",
        "description": "Sync contacts from your Android phones.",
    },
    {
        "name": "SMS",
        "description": "Real-time SMS backup. New messages trigger email + PDF.",
    },
    {
        "name": "Call Recordings",
        "description": "Upload and list call recording audio files.",
    },
    {
        "name": "Clipboard",
        "description": "Clipboard history backup from devices.",
    },
    {
        "name": "Call Logs",
        "description": "Phone call history (incoming, outgoing, missed).",
    },
]

PUBLIC_PATHS = {"/health", "/docs", "/redoc", "/openapi.json", "/"}


def setup_openapi(app: FastAPI) -> None:
    def custom_openapi():
        if app.openapi_schema:
            return app.openapi_schema

        schema = get_openapi(
            title=settings.app_name,
            version="1.0.0",
            description=(
                "Personal multi-device backup API.\n\n"
                "**Swagger UI:** `/docs`\n\n"
                "**Authentication:** Click **Authorize** and enter your `X-API-Key` "
                "(same value as `API_KEY` in `.env`).\n\n"
                "Use unique `device_id` per phone: `phone-1`, `phone-2`, `phone-3`."
            ),
            routes=app.routes,
            tags=OPENAPI_TAGS,
        )

        schema["components"]["securitySchemes"] = {
            "ApiKeyAuth": {
                "type": "apiKey",
                "in": "header",
                "name": "X-API-Key",
                "description": "API key from backend `.env` → API_KEY",
            }
        }

        for path, path_item in schema["paths"].items():
            if path in PUBLIC_PATHS:
                continue
            for operation in path_item.values():
                if isinstance(operation, dict):
                    operation["security"] = [{"ApiKeyAuth": []}]

        app.openapi_schema = schema
        return app.openapi_schema

    app.openapi = custom_openapi
