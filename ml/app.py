import json
import os
from pathlib import Path

import joblib
from fastapi import FastAPI
from pydantic import BaseModel

MODEL_DIR = Path(__file__).parent / "model"
THRESHOLD = float(os.getenv("SUGGEST_THRESHOLD", "0.5"))

model = joblib.load(MODEL_DIR / "model.joblib")
with open(MODEL_DIR / "metrics.json", encoding="utf-8") as f:
    MODEL_VERSION = json.load(f)["version"]

app = FastAPI(title="TicketHub priority suggestion")


class SuggestRequest(BaseModel):
    title: str
    description: str = ""


class SuggestResponse(BaseModel):
    priority: str | None
    confidence: float
    top_words: list[str]
    model_version: str


@app.get("/health")
def health():
    return {"status": "UP", "model_version": MODEL_VERSION}


@app.post("/suggest", response_model=SuggestResponse)
def suggest(request: SuggestRequest):
    text = request.title + " " + request.description
    probabilities = model.predict_proba([text])[0]
    best = probabilities.argmax()
    confidence = round(float(probabilities[best]), 3)

    if confidence < THRESHOLD:
        return SuggestResponse(priority=None, confidence=confidence, top_words=[], model_version=MODEL_VERSION)

    return SuggestResponse(priority=model.classes_[best], confidence=confidence,
                           top_words=top_words(text, best), model_version=MODEL_VERSION)


def top_words(text, class_index, count=3):
    vectorizer = model.named_steps["tfidf"]
    classifier = model.named_steps["clf"]
    weights = classifier.coef_ if hasattr(classifier, "coef_") else classifier.feature_log_prob_
    class_weights = weights[class_index] - weights.mean(axis=0)

    vector = vectorizer.transform([text]).toarray()[0]
    scores = vector * class_weights
    words = vectorizer.get_feature_names_out()
    best = scores.argsort()[::-1][:count]
    return [str(words[i]) for i in best if scores[i] > 0]
