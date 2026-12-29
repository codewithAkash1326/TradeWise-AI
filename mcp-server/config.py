import os
from pathlib import Path

from dotenv import load_dotenv

load_dotenv(Path(__file__).parents[1] / ".env")


class Settings:
    service_token = os.getenv("MCP_SERVICE_TOKEN", "")
    qdrant_url = os.getenv("QDRANT_URL", "http://localhost:6333")
    qdrant_collection = os.getenv("QDRANT_COLLECTION", "company_knowledge")
    embedding_model = os.getenv("EMBEDDING_MODEL", "sentence-transformers/all-MiniLM-L6-v2")
    knowledge_pdf = Path(__file__).parent / "documents" / "tradewise-customer-guide.pdf"
    portfolio_url = os.getenv("PORTFOLIO_SERVICE_URL", "http://localhost:8084")
    order_url = os.getenv("ORDER_SERVICE_URL", "http://localhost:8083")


settings = Settings()
