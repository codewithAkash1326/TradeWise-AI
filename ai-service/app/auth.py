from fastapi import Header, HTTPException


async def current_user_id(x_user_id: str | None = Header(default=None)) -> str:
    """Use the identity header added by the JWT-validating API gateway."""
    if not x_user_id or not x_user_id.strip():
        raise HTTPException(status_code=401, detail="X-User-Id header required")
    return x_user_id.strip()
