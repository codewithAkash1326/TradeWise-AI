import os
from dataclasses import dataclass
from pathlib import Path
from urllib.parse import quote_plus

from dotenv import load_dotenv

load_dotenv(Path(__file__).parents[2] / ".env")


def build_database_url() -> str:
    configured_url = os.getenv("DATABASE_URL")
    if configured_url:
        return configured_url
    password = quote_plus(os.getenv("AI_POSTGRES_PASSWORD", "tradewise-local"))
    return f"postgresql+asyncpg://tradewise:{password}@localhost:5433/tradewise_ai"


@dataclass(frozen=True)
class Settings:
    database_url: str = build_database_url()
    groq_api_key: str = os.getenv("GROQ_API_KEY", "")
    groq_models: tuple[str, ...] = tuple(
        model.strip()
        for model in os.getenv(
            "GROQ_MODELS",
            "openai/gpt-oss-120b,openai/gpt-oss-20b,qwen/qwen3.8-27b",
        ).split(",")
        if model.strip()
    )
    mcp_url: str = os.getenv("MCP_URL", "http://localhost:8001/mcp")
    mcp_service_token: str = os.getenv("MCP_SERVICE_TOKEN", "")
    idle_minutes: int = int(os.getenv("IDLE_MINUTES", "15"))


settings = Settings()
