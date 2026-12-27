from fastapi.testclient import TestClient

import app

client = TestClient(app.app)


def test_health():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "UP"


def test_suggest_critical_ticket():
    response = client.post("/suggest", json={
        "title": "Serveur de production en panne",
        "description": "Toute l'équipe est bloquée, plus personne ne peut travailler.",
    })
    body = response.json()
    assert response.status_code == 200
    assert body["priority"] == "CRITICAL"
    assert 0 <= body["confidence"] <= 1
    assert len(body["top_words"]) > 0
    assert body["model_version"] == "1.0.0"


def test_suggest_low_ticket():
    response = client.post("/suggest", json={
        "title": "Changer le fond d'écran",
        "description": "Ce n'est pas urgent, quand vous aurez le temps.",
    })
    assert response.json()["priority"] == "LOW"


def test_no_suggestion_below_threshold(monkeypatch):
    monkeypatch.setattr(app, "THRESHOLD", 1.01)
    response = client.post("/suggest", json={"title": "Serveur de production en panne"})
    body = response.json()
    assert body["priority"] is None
    assert body["top_words"] == []


def test_title_is_required():
    response = client.post("/suggest", json={"description": "sans titre"})
    assert response.status_code == 422
