# Personal Backup API

Python FastAPI backend for syncing data from your Android phones.

## Swagger UI (API Documentation)

Start the server first:

```bash
cd backend
source venv/bin/activate   # or: python3 -m venv venv && pip install -r requirements.txt
python run.py
```

| Page | URL |
|------|-----|
| **Swagger UI** (test APIs here) | http://localhost:8000/docs |
| **ReDoc** (readable docs) | http://localhost:8000/redoc |
| **OpenAPI JSON** | http://localhost:8000/openapi.json |
| **Home** (redirects to Swagger) | http://localhost:8000/ |

### Swagger — Authorize button

1. Open http://localhost:8000/docs
2. Click **Authorize** (top right)
3. Enter your API key (same as `API_KEY` in `.env`)
4. Click **Authorize** → **Close**
5. Now you can **Try it out** on any endpoint

Default API key (change in `.env`):

```
change-me-to-secure-key
```

## Setup

```bash
cp .env.example .env   # edit API_KEY and email
python run.py
```

## Device IDs

Use one per phone: `phone-1`, `phone-2`, `phone-3`

## API Endpoints

See full interactive list in Swagger UI at `/docs`.
