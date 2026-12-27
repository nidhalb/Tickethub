import csv

import joblib
from sklearn.metrics import f1_score
from sklearn.model_selection import train_test_split

from train import DATA, MODEL_DIR, SEED

MIN_F1_MACRO = 0.80


def test_model_quality_is_above_threshold():
    with open(DATA, encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    texts = [row["title"] + " " + row["description"] for row in rows]
    labels = [row["priority"] for row in rows]
    _, x_test, _, y_test = train_test_split(texts, labels, test_size=0.2, stratify=labels, random_state=SEED)

    model = joblib.load(MODEL_DIR / "model.joblib")
    f1 = f1_score(y_test, model.predict(x_test), average="macro")
    assert f1 >= MIN_F1_MACRO
