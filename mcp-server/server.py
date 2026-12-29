import asyncio
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Any

import httpx
from fastmcp import FastMCP, Context
from fastmcp.server.dependencies import get_http_headers
from pypdf import PdfReader
from qdrant_client import QdrantClient, models
from qdrant_client.models import PointStruct
from langchain_huggingface import HuggingFaceEmbeddings

from config import settings

embedding_model: HuggingFaceEmbeddings | None = None
qdrant = QdrantClient(url=settings.qdrant_url)


def seed_knowledge_base() -> None:
    global embedding_model
    embedding_model = HuggingFaceEmbeddings(model_name=settings.embedding_model)
    documents = read_knowledge_pdf(settings.knowledge_pdf)
    if not documents:
        raise ValueError(f"No readable text found in {settings.knowledge_pdf}")
    vectors = embedding_model.embed_documents([content for _, content in documents])
    vector_size = len(vectors[0]) if vectors else len(embedding_model.embed_query("dimension check"))

    if _collection_exists():
        qdrant.delete_collection(settings.qdrant_collection)

    qdrant.create_collection(
        collection_name=settings.qdrant_collection,
        vectors_config=models.VectorParams(size=vector_size, distance=models.Distance.COSINE),
    )
    points = []
    for index, ((title, content), vector) in enumerate(zip(documents, vectors)):
        points.append(
            PointStruct(
                id=index + 1,
                vector=vector,
                payload={"title": title, "content": content, "source": Path(settings.knowledge_pdf).name},
            )
        )
    qdrant.upsert(collection_name=settings.qdrant_collection, points=points)


def read_knowledge_pdf(pdf_path: Path) -> list[tuple[str, str]]:
    reader = PdfReader(str(pdf_path))
    pages = []
    for page_number, page in enumerate(reader.pages, start=1):
        content = (page.extract_text() or "").strip()
        if content:
            pages.append((f"TradeWise Customer Guide - Page {page_number}", content))
    return pages


def _collection_exists() -> bool:
    return any(item.name == settings.qdrant_collection for item in qdrant.get_collections().collections)


@asynccontextmanager
async def lifespan(app: FastMCP):
    seed_knowledge_base()
    yield


mcp = FastMCP("TradeWise private tools", lifespan=lifespan)


def authenticated_user(ctx: Context) -> str:
    headers = get_http_headers()
    if not settings.service_token or headers.get("x-service-token") != settings.service_token:
        raise PermissionError("Invalid service token")
    user_id = headers.get("x-user-id", "").strip()
    if not user_id:
        raise PermissionError("Authenticated user context is required")
    return user_id


async def get_json(url: str, user_id: str, params: dict[str, Any] | None = None) -> dict[str, Any]:
    async with httpx.AsyncClient(timeout=10) as client:
        response = await client.get(url, headers={"X-User-Id": user_id}, params=params)
        response.raise_for_status()
        return response.json()


@mcp.tool()
async def get_my_holdings(ctx: Context) -> dict[str, Any]:
    """Get the user's current portfolio summary and holdings."""
    user_id = authenticated_user(ctx)
    data = await get_json(f"{settings.portfolio_url}/api/v1/portfolio/me", user_id)
    return {key: data.get(key) for key in ("totalInvested", "currentValue", "totalPnl", "totalPnlPercent", "holdings")}


@mcp.tool()
async def get_my_orders(ctx: Context, page: int = 0) -> dict[str, Any]:
    """Get a small page of the user's recent orders."""
    user_id = authenticated_user(ctx)
    data = await get_json(f"{settings.order_url}/api/v1/orders", user_id, {"page": max(0, page), "size": 10})
    return {"orders": data.get("content", []), "page": data.get("number", page), "totalElements": data.get("totalElements", 0)}


@mcp.tool()
async def search_knowledge_base(query: str, ctx: Context) -> list[dict[str, str]]:
    """Search the customer guide for company and product information."""
    authenticated_user(ctx)
    if embedding_model is None:
        raise RuntimeError("Embedding model has not started")
    vector = await asyncio.to_thread(embedding_model.embed_query, query)
    result = await asyncio.to_thread(
        qdrant.query_points,
        collection_name=settings.qdrant_collection,
        query=vector,
        limit=4,
        with_payload=True,
    )
    matches = result.points
    return [
        {"title": str(item.payload.get("title", "")), "content": str(item.payload.get("content", ""))}
        for item in matches
    ]


if __name__ == "__main__":
    mcp.run(transport="http", host="127.0.0.1", port=8001, path="/mcp")
