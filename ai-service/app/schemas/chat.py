from pydantic import BaseModel, Field


class MessageInput(BaseModel):
    text: str = Field(min_length=1, max_length=4000)
