# Refonte UI/UX — Télécommande Samsung 2.0.0

Branche : `refonte-ui` (sauvegarde de la version fonctionnelle : tag `sauvegarde-v3-fonctionnelle`, commit bbdf877, APK n°3).

## Modifications
- Nouveau système graphique : boutons bombés (dégradé, bordure métallique, reflet), halo bleu, pavés circulaires, effet de pression, retour haptique configurable, mode sombre par défaut et mode clair.
- Icônes : 52 icônes vectorielles XML (`res/drawable/ic_*.xml`), aucun émoji, aucun caractère spécial.
- Interface plein écran (derrière la barre d'état et la caméra, marges système respectées) ; les rangées s'étirent sur toute la hauteur, défilement seulement si l'écran est trop petit.
- Barre de navigation commune : Télévision, Barre de son, Sources, Paramètres. En-tête : Samsung, titre, état réel des deux appareils (pastilles cliquables), accès aux paramètres. Aucune photo d'appareil.
- Télécommande TV selon la maquette. **Bloc des chiffres supprimé à la demande du propriétaire** (1 à 9, 0, TTX/MIX, PRE-CH).
- Télécommande barre de son selon la maquette, état réel (alimentation, volume, muet, source) lu sur SmartThings, fonctions non exposées grisées avec explication au toucher.
- Écran Sources (TV et barre de son), écran Paramètres (apparence, TV, barre de son, disposition, applications, sécurité).
- Sécurité : jetons et identifiants chiffrés (AES-GCM, clé Android Keystore), masqués, aucun journal, sauvegarde Android désactivée, migration automatique des anciennes valeurs en clair.
- Protocoles de communication inchangés (SamsungRemote.kt et SmartThingsClient.kt non modifiés).
- Dépendance AndroidX supprimée (Activity et thème Material du système).
- Version 2.0.0 ; Android 8.0 minimum.

## Matrice des commandes — Télévision (WebSocket Samsung, port 8002)
Statut : « testé » = confirmé sur la TV UA75NU8000 en version 1 ; « non testé » = code envoyé, à valider.

| Commande | Touche envoyée | Statut |
|---|---|---|
| Marche/arrêt | KEY_POWER | testé (extinction ; l'allumage à froid est impossible par ce protocole) |
| Accueil / Smart Hub | KEY_HOME (les deux boutons envoient la même touche) | testé |
| Menu, Guide, Info | KEY_MENU, KEY_GUIDE, KEY_INFO | testé |
| Haut, Bas, Gauche, Droite, OK | KEY_UP, KEY_DOWN, KEY_LEFT, KEY_RIGHT, KEY_ENTER | testé |
| Retour, Exit, Outils | KEY_RETURN, KEY_EXIT, KEY_TOOLS | testé |
| Source, HDMI | KEY_SOURCE, KEY_HDMI | testé |
| Volume +/−, Chaîne +/− | KEY_VOLUP, KEY_VOLDOWN, KEY_CHUP, KEY_CHDOWN | testé (appui long : répétition) |
| Muet, Liste des chaînes | KEY_MUTE, KEY_CH_LIST | testé |
| A rouge, B vert, C jaune, D bleu | KEY_RED, KEY_GREEN, KEY_YELLOW, KEY_CYAN | non testé |
| P.SIZE, Sous-titres, Audio-description | KEY_PICTURE_SIZE, KEY_SUB_TITLE, KEY_AD | non testé |
| Retour rapide, Avance rapide, Lecture, Pause, Stop, Enreg. | KEY_REWIND, KEY_FF, KEY_PLAY, KEY_PAUSE, KEY_STOP, KEY_REC | non testé (Lecture et Pause gardent chacune leur action) |
| Applications (Netflix, Prime Video, Disney+, YouTube) | lancement par identifiant d'application | non testé |
| Chiffres 1 à 9, 0, TTX/MIX, PRE-CH | — | retirés de l'interface à la demande du propriétaire |
| Piste précédente/suivante de la maquette | — | absentes (aucune touche TV équivalente fiable) |

## Matrice des commandes — Barre de son HW-Q850D (SmartThings, jeton personnel)
| Fonction | Capacité SmartThings | Statut |
|---|---|---|
| Allumer, Éteindre | switch on/off | non testé |
| Volume +/−, curseur de volume, niveau réel | audioVolume | non testé |
| Muet, Réactiver le son, état réel | audioMute | non testé |
| Lecture, Pause, Stop | mediaPlayback | non testé |
| Source (suivante), liste des sources | mediaInputSource | non testé ; sources affichées seulement si la barre les déclare |
| Piste précédente/suivante | mediaTrackControl | activées seulement si la capacité est exposée |
| Modes sonores (Standard, Cinéma, Musique, Voix, Nuit, Adaptive, Game, SpaceFit, Surround) | custom.soundmode | activés seulement si la barre déclare un mode correspondant ; à vérifier avec « Diagnostic » |
| Caisson de basses, niveaux des canaux, égaliseur, basses/médiums/aigus | — | indisponibles : non exposés (grisés) |
| Bluetooth (appairage) | — | indisponible : non pilotable par une application tierce |
| Info, Dolby Atmos, DTS:X (indicateurs) | — | indisponibles : non exposés |
| Source optique | — | la barre n'expose pas toujours « optique » ; affichée seulement si listée |

## Limites techniques
- Mise sous tension de la TV à froid : impossible sans Wake-on-LAN (adresse MAC requise), non implémenté.
- Jeton SmartThings personnel valable 24 h : à régénérer (l'en-tête passe à « jeton expiré »).
- Logos des applications : logotypes dessinés (pas les logos officiels, soumis à licence). Pour utiliser les logos officiels, ajouter des fichiers `res/drawable/logo_netflix`, `logo_prime`, `logo_disney`, `logo_youtube` : ils sont repris automatiquement.
- Recherche automatique de la TV : détecte les appareils dont le port 8002 est ouvert sur le réseau local.
- Écran de couverture du razr (presque carré) : l'écran défile si les touches ne tiennent pas.

## État des vérifications
- Contrôle syntaxique du Kotlin et validité des XML : réalisés.
- Compilation Android, tests unitaires, tests de non-régression et captures d'écran réelles : non réalisés dans cet environnement (pas de SDK Android) ; à faire par la compilation GitHub puis l'essai sur le razr 50s avec les équipements réels. Aucune commande n'est simulée : un échec s'affiche.

## Retour à la version précédente
- Code : `git checkout main` (ou `git checkout sauvegarde-v3-fonctionnelle`).
- Application : réinstaller l'APK n°3 (artefact du build du 19/12/2026) ; les réglages sont conservés.
