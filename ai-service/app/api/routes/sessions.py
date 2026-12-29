from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Response, status
from sqlalchemy import func, select, update
from sqlalchemy.ext.asyncio import AsyncSession

from app import checkpointer
from app.agent import answer_message
from app.auth import current_user_id
from app.db import get_db
from app.models import ChatMessage, ChatSession
from app.schemas.chat import MessageInput

router = APIRouter(prefix="/sessions", tags=["sessions"])


@router.post("", status_code=status.HTTP_201_CREATED)
async def create_session(
    user_id: str = Depends(current_user_id),
    db: AsyncSession = Depends(get_db),
):
    session = ChatSession(user_id=user_id)
    db.add(session)
    await db.commit()
    await db.refresh(session)
    return {"session_id": str(session.id)}


@router.post("/{session_id}/messages")
async def send_message(
    session_id: UUID,
    body: MessageInput,
    user_id: str = Depends(current_user_id),
    db: AsyncSession = Depends(get_db),
):
    claimed = await db.execute(
        update(ChatSession)
        .where(
            ChatSession.id == session_id,
            ChatSession.user_id == user_id,
            ChatSession.ended_at.is_(None),
            ChatSession.busy_since.is_(None),
        )
        .values(busy_since=func.now(), last_active_at=func.now())
    )
    await db.commit()
    if claimed.rowcount != 1:
        raise HTTPException(status_code=409, detail="Session is closed, busy, or unavailable")

    db.add(ChatMessage(session_id=session_id, role="user", content=body.text))
    await db.commit()

    try:
        answer = await answer_message(user_id, str(session_id), body.text)
        
        session = await db.scalar(select(ChatSession).where(ChatSession.id == session_id))
        
        if session is None or session.ended_at is not None:
            await checkpointer.checkpointer.adelete_thread(str(session_id))
            raise HTTPException(status_code=409, detail="Session was closed while processing")
        
        db.add(ChatMessage(session_id=session_id, role="assistant", content=answer))
        
        session.busy_since = None
        await db.commit()
        
        return {"answer": answer}
    finally:
        await db.execute(
            update(ChatSession)
            .where(ChatSession.id == session_id, ChatSession.ended_at.is_(None))
            .values(busy_since=None)
        )
        await db.commit()


@router.delete("/{session_id}", status_code=status.HTTP_204_NO_CONTENT)
async def close_session(
    session_id: UUID,
    user_id: str = Depends(current_user_id),
    db: AsyncSession = Depends(get_db),
):
    result = await db.execute(
        update(ChatSession)
        .where(ChatSession.id == session_id, ChatSession.user_id == user_id, ChatSession.ended_at.is_(None))
        .values(ended_at=func.now(), busy_since=None)
    )
    await db.commit()
    if result.rowcount != 1:
        raise HTTPException(status_code=404, detail="Open session not found")
    await checkpointer.checkpointer.adelete_thread(str(session_id))
    return Response(status_code=status.HTTP_204_NO_CONTENT)
