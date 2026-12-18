INSERT INTO teams (name, description) VALUES
    ('Support', 'Assistance aux utilisateurs : comptes, postes de travail, logiciels'),
    ('Réseau', 'Infrastructure réseau : Wi-Fi, VPN, pare-feu, serveurs'),
    ('Développement', 'Applications internes et outils métier');

INSERT INTO users (keycloak_id, name, email, team_id, app_role, business_role) VALUES
    ('421fd639-3dea-4926-90ea-e4bf67434054', 'Root', 'root@tickethub.local', NULL, 'SUPER_USER', NULL),
    ('b387fec0-9dea-4826-a57a-acefef0ae69c', 'Lina', 'lina@tickethub.local', (SELECT id FROM teams WHERE name = 'Support'), 'TEAM_ADMIN', 'SUPPORT'),
    ('5a51f307-2cf9-427b-a501-ddfcbcd7ab62', 'Karim', 'karim@tickethub.local', (SELECT id FROM teams WHERE name = 'Support'), 'AGENT', 'SUPPORT'),
    ('691a48d3-1b4b-404d-8779-0eab784d4c5b', 'Sofia', 'sofia@tickethub.local', (SELECT id FROM teams WHERE name = 'Réseau'), 'AGENT', 'TECHNICIAN');

UPDATE teams SET team_admin_id = (SELECT id FROM users WHERE email = 'lina@tickethub.local') WHERE name = 'Support';

INSERT INTO tickets (title, description, status, priority, team_id, creator_id, assignee_id, created_at, updated_at, deleted_at)
SELECT v.title,
       v.description,
       v.status,
       v.priority,
       t.id,
       c.id,
       a.id,
       now() - make_interval(days => v.days_ago),
       CASE WHEN v.status = 'OPEN' THEN now() - make_interval(days => v.days_ago)
            ELSE now() - make_interval(days => v.days_ago) + interval '3 hours' END,
       CASE WHEN v.deleted THEN now() ELSE NULL END
FROM (VALUES
    ('Mot de passe expiré', 'Je ne peux plus me connecter à ma session Windows, le mot de passe a expiré.', 'DONE', 'NORMAL', 'Support', 'lina', 'karim', 30, false),
    ('Imprimante du 2e étage bloquée', 'L''imprimante affiche un bourrage papier mais il n''y a rien dedans.', 'DONE', 'LOW', 'Support', 'karim', 'karim', 29, false),
    ('Outlook ne synchronise plus', 'Les nouveaux mails n''arrivent plus depuis ce matin dans Outlook.', 'DONE', 'HIGH', 'Support', 'lina', 'karim', 27, false),
    ('Écran qui clignote', 'Mon deuxième écran clignote toutes les quelques secondes.', 'DONE', 'LOW', 'Support', 'karim', 'karim', 26, false),
    ('Installer Teams sur un nouveau poste', 'Nouvel arrivant au service comptabilité, Teams n''est pas installé.', 'DONE', 'NORMAL', 'Support', 'lina', 'karim', 24, false),
    ('Compte bloqué après plusieurs essais', 'Le compte de l''utilisateur est verrouillé après trois tentatives.', 'DONE', 'HIGH', 'Support', 'karim', 'karim', 22, false),
    ('Clavier défectueux', 'Plusieurs touches du clavier ne répondent plus.', 'DONE', 'LOW', 'Support', 'lina', 'karim', 20, false),
    ('Accès refusé au dossier partagé RH', 'Je n''ai plus accès au dossier partagé des ressources humaines.', 'IN_PROGRESS', 'HIGH', 'Support', 'lina', 'karim', 12, false),
    ('Ordinateur très lent au démarrage', 'Le PC met plus de dix minutes à démarrer chaque matin.', 'IN_PROGRESS', 'NORMAL', 'Support', 'karim', 'karim', 10, false),
    ('Licence Office expirée', 'Word affiche un message indiquant que la licence a expiré.', 'IN_PROGRESS', 'HIGH', 'Support', 'lina', 'karim', 8, false),
    ('Application de paie inaccessible', 'Toute l''équipe paie est bloquée, l''application ne s''ouvre plus.', 'IN_PROGRESS', 'CRITICAL', 'Support', 'lina', 'karim', 2, false),
    ('Webcam non détectée', 'La webcam intégrée n''apparaît plus dans Teams.', 'IN_PROGRESS', 'NORMAL', 'Support', 'karim', 'karim', 5, false),
    ('Demande de second écran', 'Je souhaiterais un second écran pour mon poste.', 'OPEN', 'LOW', 'Support', 'karim', NULL, 7, false),
    ('Mise à jour Windows en échec', 'La mise à jour échoue et le poste redémarre en boucle.', 'OPEN', 'HIGH', 'Support', 'lina', NULL, 4, false),
    ('Souris sans fil ne fonctionne plus', 'La souris ne répond plus même avec des piles neuves.', 'OPEN', 'LOW', 'Support', 'karim', NULL, 3, false),
    ('Création d''un compte pour un stagiaire', 'Un stagiaire arrive lundi, il lui faut un compte et une adresse mail.', 'OPEN', 'NORMAL', 'Support', 'lina', NULL, 3, false),
    ('Messagerie pleine', 'Ma boîte mail est pleine, je ne reçois plus de messages.', 'OPEN', 'NORMAL', 'Support', 'karim', NULL, 2, false),
    ('Virus détecté par l''antivirus', 'L''antivirus signale un fichier infecté dans les téléchargements.', 'OPEN', 'CRITICAL', 'Support', 'lina', NULL, 1, false),
    ('Logiciel de dessin à installer', 'Besoin d''un logiciel de dessin pour le service communication.', 'OPEN', 'LOW', 'Support', 'karim', NULL, 1, false),
    ('Téléphone IP sans tonalité', 'Le téléphone de l''accueil n''a plus de tonalité.', 'OPEN', 'NORMAL', 'Support', 'lina', NULL, 0, false),
    ('Ancien ticket de test', 'Ticket créé par erreur pendant les tests.', 'OPEN', 'LOW', 'Support', 'karim', NULL, 15, true),
    ('Doublon imprimante', 'Doublon du ticket sur l''imprimante du 2e étage.', 'DONE', 'LOW', 'Support', 'lina', 'karim', 28, true),
    ('Wi-Fi instable en salle de réunion', 'La connexion Wi-Fi coupe régulièrement dans la grande salle.', 'DONE', 'NORMAL', 'Réseau', 'sofia', 'sofia', 25, false),
    ('VPN impossible depuis le domicile', 'Le VPN refuse la connexion avec une erreur d''authentification.', 'DONE', 'HIGH', 'Réseau', 'root', 'sofia', 23, false),
    ('Câble réseau endommagé', 'Le câble réseau du bureau 104 est coupé.', 'DONE', 'LOW', 'Réseau', 'sofia', 'sofia', 21, false),
    ('Switch du 1er étage en panne', 'Plus aucun poste du 1er étage n''a accès au réseau.', 'DONE', 'CRITICAL', 'Réseau', 'root', 'sofia', 18, false),
    ('Renouvellement du certificat SSL', 'Le certificat du site intranet expire dans une semaine.', 'DONE', 'HIGH', 'Réseau', 'sofia', 'sofia', 16, false),
    ('Débit internet très faible', 'Le débit est très faible depuis ce matin sur tout le site.', 'IN_PROGRESS', 'HIGH', 'Réseau', 'root', 'sofia', 6, false),
    ('Ouverture d''un port sur le pare-feu', 'Le prestataire a besoin du port 8443 ouvert vers son serveur.', 'IN_PROGRESS', 'NORMAL', 'Réseau', 'sofia', 'sofia', 5, false),
    ('Serveur de fichiers inaccessible', 'Le serveur de fichiers ne répond plus, tous les services sont touchés.', 'IN_PROGRESS', 'CRITICAL', 'Réseau', 'root', 'sofia', 1, false),
    ('Borne Wi-Fi à ajouter', 'La cafétéria n''est pas couverte par le Wi-Fi.', 'OPEN', 'LOW', 'Réseau', 'sofia', NULL, 9, false),
    ('Accès VPN pour un prestataire', 'Créer un accès VPN temporaire pour un prestataire externe.', 'OPEN', 'NORMAL', 'Réseau', 'root', NULL, 4, false),
    ('Coupure réseau intermittente', 'Le réseau coupe quelques secondes plusieurs fois par jour.', 'OPEN', 'HIGH', 'Réseau', 'sofia', NULL, 3, false),
    ('Adresse IP en conflit', 'Un message de conflit d''adresse IP apparaît sur deux postes.', 'OPEN', 'NORMAL', 'Réseau', 'sofia', NULL, 2, false),
    ('Sauvegarde du routeur', 'Mettre en place une sauvegarde automatique de la configuration du routeur.', 'OPEN', 'LOW', 'Réseau', 'root', NULL, 2, false),
    ('Attaque suspecte sur le pare-feu', 'Nombreuses tentatives de connexion bloquées depuis une adresse inconnue.', 'OPEN', 'CRITICAL', 'Réseau', 'root', NULL, 0, false),
    ('Test réseau à supprimer', 'Ticket de test à supprimer.', 'OPEN', 'LOW', 'Réseau', 'sofia', NULL, 11, true),
    ('Bouton Enregistrer sans effet', 'Dans l''application de congés, le bouton Enregistrer ne fait rien.', 'OPEN', 'HIGH', 'Développement', 'root', NULL, 14, false),
    ('Export Excel incomplet', 'L''export Excel des ventes ne contient que les 100 premières lignes.', 'OPEN', 'NORMAL', 'Développement', 'root', NULL, 13, false),
    ('Erreur 500 sur le portail client', 'Le portail client affiche une erreur 500 à la connexion.', 'OPEN', 'CRITICAL', 'Développement', 'root', NULL, 1, false),
    ('Ajouter un filtre par date', 'Les utilisateurs veulent filtrer les commandes par date.', 'OPEN', 'LOW', 'Développement', 'root', NULL, 12, false),
    ('Traduction anglaise manquante', 'Certaines pages de l''intranet ne sont pas traduites en anglais.', 'OPEN', 'LOW', 'Développement', 'root', NULL, 10, false),
    ('Calcul des heures supplémentaires faux', 'Le calcul des heures supplémentaires ne prend pas en compte les jours fériés.', 'OPEN', 'HIGH', 'Développement', 'root', NULL, 9, false),
    ('Page d''accueil lente', 'La page d''accueil de l''intranet met plusieurs secondes à charger.', 'OPEN', 'NORMAL', 'Développement', 'root', NULL, 8, false),
    ('Mot de passe affiché dans les logs', 'Les mots de passe apparaissent en clair dans les logs de l''application.', 'OPEN', 'CRITICAL', 'Développement', 'root', NULL, 6, false),
    ('Mise à jour de la bibliothèque PDF', 'La bibliothèque de génération PDF n''est plus maintenue.', 'OPEN', 'NORMAL', 'Développement', 'root', NULL, 5, false),
    ('Ajout d''un logo sur les factures', 'Le service commercial veut le nouveau logo sur les factures.', 'OPEN', 'LOW', 'Développement', 'root', NULL, 4, false),
    ('Notification mail non envoyée', 'Les validations de congés n''envoient plus de mail au manager.', 'OPEN', 'HIGH', 'Développement', 'root', NULL, 3, false),
    ('Tri des colonnes cassé', 'Le tri par nom ne fonctionne plus dans la liste des clients.', 'OPEN', 'NORMAL', 'Développement', 'root', NULL, 2, false),
    ('Ancienne demande annulée', 'Demande annulée par le service commercial.', 'OPEN', 'LOW', 'Développement', 'root', NULL, 20, true)
) AS v(title, description, status, priority, team, creator, assignee, days_ago, deleted)
JOIN teams t ON t.name = v.team
JOIN users c ON c.email = v.creator || '@tickethub.local'
LEFT JOIN users a ON a.email = v.assignee || '@tickethub.local';
