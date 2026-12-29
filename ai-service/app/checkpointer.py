from langgraph.checkpoint.postgres.aio import AsyncPostgresSaver

from app.config import settings

checkpointer = None
_context = None


async def start() -> None:
    global checkpointer, _context
    checkpoint_url = settings.database_url.replace("+asyncpg", "")
    _context = AsyncPostgresSaver.from_conn_string(checkpoint_url)
    checkpointer = await _context.__aenter__()
    await checkpointer.setup()


async def stop() -> None:
    if _context is not None:
        await _context.__aexit__(None, None, None)
