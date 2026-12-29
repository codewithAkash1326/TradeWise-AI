import asyncio
from contextlib import asynccontextmanager

from fastapi import FastAPI

from app import checkpointer
from app.api.routes import sessions_router
from app.db import close_db, init_db
from app.services.session_cleanup import clean_idle_sessions


@asynccontextmanager
async def lifespan(app : FastAPI):
    await init_db()
    await checkpointer.start()
    cleanup_task = asyncio.create_task(clean_idle_sessions())
    try:
        yield
    finally:
        cleanup_task.cancel()
        try:
            await cleanup_task
        except asyncio.CancelledError:
            pass
        await checkpointer.stop()
        await close_db()


app = FastAPI(title="TradeWise AI", lifespan=lifespan)
app.include_router(sessions_router)


@app.get("/health")
def health():
    return {"status": "ok"}
