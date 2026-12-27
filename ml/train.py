import csv
import json
from pathlib import Path

import joblib
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import classification_report, f1_score
from sklearn.model_selection import train_test_split
from sklearn.naive_bayes import ComplementNB
from sklearn.pipeline import Pipeline

from preprocessing import clean_text

SEED = 42
MODEL_VERSION = "1.0.0"
BASE = Path(__file__).parent
DATA = BASE / "data" / "tickets.csv"
MODEL_DIR = BASE / "model"


def load_data():
    with open(DATA, encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    texts = [row["title"] + " " + row["description"] for row in rows]
    labels = [row["priority"] for row in rows]
    return texts, labels


def build(classifier):
    vectorizer = TfidfVectorizer(preprocessor=clean_text, ngram_range=(1, 2), min_df=2, sublinear_tf=True)
    return Pipeline([("tfidf", vectorizer), ("clf", classifier)])


def main():
    texts, labels = load_data()
    x_train, x_test, y_train, y_test = train_test_split(
        texts, labels, test_size=0.2, stratify=labels, random_state=SEED)

    candidates = {
        "logistic_regression": LogisticRegression(class_weight="balanced", max_iter=1000, random_state=SEED),
        "complement_nb": ComplementNB(),
    }

    results = {}
    best_name, best_model, best_f1 = None, None, -1.0
    for name, classifier in candidates.items():
        model = build(classifier)
        model.fit(x_train, y_train)
        predictions = model.predict(x_test)

        f1 = f1_score(y_test, predictions, average="macro")
        report = classification_report(y_test, predictions, output_dict=True, zero_division=0)
        results[name] = {
            "f1_macro": round(f1, 3),
            "per_priority": {
                p: {"precision": round(report[p]["precision"], 3), "recall": round(report[p]["recall"], 3)}
                for p in sorted(set(labels))
            },
        }
        print(f"\n=== {name} === F1 macro = {f1:.3f}")
        print(classification_report(y_test, predictions, zero_division=0))

        if f1 > best_f1:
            best_name, best_model, best_f1 = name, model, f1

    MODEL_DIR.mkdir(exist_ok=True)
    joblib.dump(best_model, MODEL_DIR / "model.joblib")
    metrics = {"version": MODEL_VERSION, "best_model": best_name, "models": results}
    with open(MODEL_DIR / "metrics.json", "w", encoding="utf-8") as f:
        json.dump(metrics, f, indent=2)
    print(f"Best model: {best_name} (F1 macro = {best_f1:.3f}), saved in {MODEL_DIR}")


if __name__ == "__main__":
    main()
