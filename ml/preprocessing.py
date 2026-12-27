import re
import unicodedata

STOPWORDS = {
    "a", "au", "aux", "avec", "ce", "ces", "cet", "cette", "dans", "de", "des", "du", "elle", "en", "est",
    "et", "il", "ils", "je", "j", "la", "le", "les", "leur", "l", "ma", "mais", "me", "mes", "mon", "ne",
    "nous", "on", "ou", "par", "pas", "pour", "qu", "que", "qui", "sa", "se", "ses", "son", "sur", "ta",
    "te", "tes", "ton", "tu", "un", "une", "vos", "votre", "vous", "y", "d", "c", "n", "s", "m", "t",
    "merci", "bonjour", "avance",
}


def remove_accents(text):
    normalized = unicodedata.normalize("NFD", text)
    return "".join(c for c in normalized if unicodedata.category(c) != "Mn")


def clean_text(text):
    text = remove_accents(text.lower())
    text = re.sub(r"[^a-z]+", " ", text)
    words = [w for w in text.split() if w not in STOPWORDS and len(w) > 1]
    return " ".join(words)
