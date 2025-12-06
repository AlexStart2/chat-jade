from fastapi import FastAPI
from pydantic import BaseModel
import ollama

app = FastAPI()
MODEL = 'gemma3:12b'


class LlmRequest(BaseModel):
    task: str
    content: str
    extra_param: str = ""

class LlmResponse(BaseModel):
    result: str

@app.post("/process", response_model=LlmResponse)
async def process_llm(request: LlmRequest):
    print(f"Received task: {request.task}")
    
    prompt = ""
    
    # 1. Logică pentru CHAT
    if request.task == "chat":
        response = ollama.chat(model=MODEL, messages=[
            {'role': 'user', 'content': request.content},
        ])
        return LlmResponse(result=response['message']['content'])

    elif request.task == "translate":
        target = request.extra_param if request.extra_param else "English"
        
        prompt = f"Translate the following text strictly into {target}. Output ONLY the translation: {request.content}"
        
        response = ollama.generate(model=MODEL, prompt=prompt)
        return LlmResponse(result=response['response'])

    elif request.task == "moderate":
        prompt = f"Does the following text contain insults or toxic language? Answer strictly with 'YES' or 'NO': {request.content}"
        response = ollama.generate(model=MODEL, prompt=prompt)
        clean_response = response['response'].strip().upper()
        if "YES" in clean_response:
            return LlmResponse(result="YES")
        else:
            return LlmResponse(result="NO")

    return LlmResponse(result="Error: Unknown task")