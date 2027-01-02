"""Local API bearer token helper; remote clients must use a machine-owner token."""
import hmac
import ipaddress
import os

from fastapi import Header, HTTPException, Request


def require_auth(
    request: Request,
    authorization: str | None = Header(default=None),
):
    expected = os.getenv("GOPALUH_API_TOKEN", "")
    client_host = request.client.host if request.client else ""

    # Never trust forwarded headers for this decision: the direct peer address
    # determines whether an unauthenticated request is local or remote.
    try:
        remote_client = not ipaddress.ip_address(client_host).is_loopback
    except ValueError:
        # Test clients and local socket adapters may use non-IP host labels.
        remote_client = False

    if not expected:
        if remote_client:
            raise HTTPException(
                503,
                "Remote access is disabled until GOPALUH_API_TOKEN is configured.",
            )
        return True

    scheme, _, supplied = (authorization or "").partition(" ")
    if scheme.lower() != "bearer" or not hmac.compare_digest(supplied.strip(), expected):
        raise HTTPException(401, "Valid bearer token required")
    return True
