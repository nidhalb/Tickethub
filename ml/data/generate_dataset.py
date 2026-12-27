import csv
import random
from pathlib import Path

SEED = 42
TOTAL = 800
SHARE = {"LOW": 0.25, "NORMAL": 0.40, "HIGH": 0.23, "CRITICAL": 0.12}
NOISE = 0.07
MIXED = 0.25

APPS = ["la paie", "le CRM", "l'ERP", "l'intranet", "la messagerie", "le site client", "la comptabilité", "le logiciel RH"]
SERVICES = ["comptabilité", "RH", "commercial", "support", "logistique", "direction"]

TITLES = {
    "CRITICAL": [
        "Serveur de production en panne", "Plus aucun accès à {app}", "Suspicion de piratage",
        "Base de données inaccessible", "Site client hors service", "Rançongiciel détecté",
        "Perte de données sur le serveur", "Panne générale du réseau", "{app} complètement arrêté",
    ],
    "HIGH": [
        "Impossible d'envoyer des mails", "VPN ne fonctionne plus", "Erreur sur {app}",
        "Accès refusé au dossier partagé", "Imprimante du service en panne", "Commandes bloquées dans {app}",
        "Connexion Wi-Fi coupée dans le service", "Licence expirée sur {app}",
    ],
    "NORMAL": [
        "Mot de passe expiré", "Outlook très lent", "Imprimante qui bourre", "Problème d'affichage sur {app}",
        "Logiciel à installer", "Ordinateur lent au démarrage", "Webcam non détectée",
        "Mise à jour Windows en échec", "Problème de synchronisation du calendrier",
    ],
    "LOW": [
        "Demande de second écran", "Changer le fond d'écran", "Faute d'orthographe sur l'intranet",
        "Demande de nouveau clavier", "Question sur {app}", "Suggestion d'amélioration pour {app}",
        "Ajouter un raccourci sur le bureau", "Demande de formation sur {app}",
    ],
}

PROBLEMS = {
    "CRITICAL": [
        "Toute l'équipe {service} est bloquée depuis {duree}.", "Plus personne ne peut travailler.",
        "Les clients ne peuvent plus passer commande.", "Des fichiers ont été chiffrés sur plusieurs postes.",
        "La production est arrêtée.", "Toutes les données de la journée semblent perdues.",
        "Aucun utilisateur ne peut se connecter à {app}.",
    ],
    "HIGH": [
        "Plusieurs collègues du service {service} sont concernés.", "C'est bloquant pour la clôture de demain.",
        "Nous ne pouvons plus valider les commandes depuis {duree}.", "Le service {service} ne peut plus imprimer.",
        "Je ne peux plus travailler à distance.", "Le problème touche toute l'équipe {service}.",
    ],
    "NORMAL": [
        "Le problème ne concerne que mon poste.", "Je peux continuer à travailler mais c'est gênant.",
        "Cela arrive de temps en temps depuis {duree}.", "J'ai redémarré mais rien ne change.",
        "Un collègue m'a dépanné en attendant.", "Le message d'erreur apparaît au démarrage.",
    ],
    "LOW": [
        "Ce n'est pas urgent.", "Quand vous aurez le temps.", "Ce serait plus confortable pour travailler.",
        "Juste une petite remarque.", "Aucun impact sur mon travail.", "À prévoir pour le mois prochain si possible.",
    ],
}

EXTRAS = [
    "", "Merci d'avance.", "Je suis au bureau {bureau}.", "Voir la capture jointe.",
    "Mon numéro de poste est le {bureau}.", "Merci de me tenir informé.",
]

DURATIONS = ["ce matin", "hier", "une heure", "deux jours", "lundi"]
NEIGHBOURS = {"LOW": ["NORMAL"], "NORMAL": ["LOW", "HIGH"], "HIGH": ["NORMAL", "CRITICAL"], "CRITICAL": ["HIGH"]}


def fill(text, rng):
    return text.format(app=rng.choice(APPS), service=rng.choice(SERVICES),
                       duree=rng.choice(DURATIONS), bureau=rng.randint(100, 450))


def make_ticket(priority, rng):
    title = fill(rng.choice(TITLES[priority]), rng)
    second = rng.choice(NEIGHBOURS[priority]) if rng.random() < MIXED else priority
    sentences = [rng.choice(PROBLEMS[priority]), rng.choice(PROBLEMS[second]), rng.choice(EXTRAS)]
    description = " ".join(fill(s, rng) for s in sentences if s)
    if rng.random() < NOISE:
        priority = rng.choice(NEIGHBOURS[priority])
    return title, description, priority


def main():
    rng = random.Random(SEED)
    rows = []
    for priority, share in SHARE.items():
        for _ in range(int(TOTAL * share)):
            rows.append(make_ticket(priority, rng))
    rng.shuffle(rows)

    path = Path(__file__).parent / "tickets.csv"
    with open(path, "w", newline="", encoding="utf-8") as f:
        writer = csv.writer(f)
        writer.writerow(["title", "description", "priority"])
        writer.writerows(rows)
    print(f"{len(rows)} tickets written to {path}")


if __name__ == "__main__":
    main()
