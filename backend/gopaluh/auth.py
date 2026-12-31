"""Local API bearer token helper; the token is configured by the machine owner."""
import hmac
import os
from fastapi import Header, HTTPException

def require_auth(authorization: str | None = Header(default=None)):
    expected = os.getenv("GOPALUH_API_TOKEN", "")
    # Loopback development can stay convenient; remote binds require an explicit secret.
    if not expected:
        return True
    supplied = authorization.removeprefix("Bearer ") if authorization else ""
    if not hmac.compare_digest(supplied, expected):
        raise HTTPException(401, "Valid bearer token required")
    return True
