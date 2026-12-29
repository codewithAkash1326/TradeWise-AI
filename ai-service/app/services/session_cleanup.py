import asyncio
from datetime import datetime, timedelta, timezone

from sqlalchemy import func, select, update

from app import checkpointer
from app.config import settings
from app.db import AsyncSessionLocal
from app.models import ChatSession


async def clean_idle_sessions() -> None:
    while True:
        await asyncio.sleep(60)
        cutoff = datetime.now(timezone.utc) - timedelta(minutes=settings.idle_minutes)
        async with AsyncSessionLocal() as db:
            expired_result = await db.scalars(
                select(ChatSession.id).where(
                    ChatSession.ended_at.is_(None),
                    ChatSession.busy_since.is_(None),
                    ChatSession.last_active_at < cutoff,
                )
            )
            expired = list(expired_result.all())
            if expired:
                result = await db.execute(
                    update(ChatSession)
                    .where(ChatSession.id.in_(expired), ChatSession.busy_since.is_(None))
                    .values(ended_at=func.now())
                    .returning(ChatSession.id)
                )
                await db.commit()
                expired = list(result.scalars().all())
        for session_id in expired:
            await checkpointer.checkpointer.adelete_thread(str(session_id))
