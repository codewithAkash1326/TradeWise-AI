from collections.abc import AsyncIterator

from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine

from app.config import settings
from app.models import ChatMessage, ChatSession
from app.models.base import Base


engine = create_async_engine(settings.database_url, pool_pre_ping=True)
AsyncSessionLocal = async_sessionmaker(engine, expire_on_commit=False)


async def init_db() -> None:
    """Create application tables once when the API starts."""
    
    async with engine.begin() as connection:
        
        await connection.run_sync(Base.metadata.create_all)


async def get_db():

    db = AsyncSessionLocal()

    try:
        yield db

    finally:
        await db.close()


async def close_db() -> None:
    await engine.dispose()
