# Tournage des vidéos Proscenium

## Avant de filmer
1. Fermer puis rouvrir CurseForge : profil **Proscenium Showcase** (Minecraft 1.21.1, NeoForge 21.1.267). Lancer.
2. Réglages déjà posés : anglais, plein écran, échelle d'interface 3, 120 FPS, musique coupée, pack activé.
3. OBS : 1920x1080, 60 FPS, source « Capture de jeu », MP4 ou MKV, CQP 16-18 (NVENC). Garder le curseur visible.
4. Créer le monde `Showcase` (Creative, Default, cheats), taper les premières commandes de `video-extras/commands.txt`.
5. Répéter une fois sans enregistrer. Fermer les notifications.

## Vidéo 1, la bande-annonce (40 à 45 s, publique)
Filmer chaque plan 5 s de plus que prévu, souris lente.

| Temps | Plan | Geste | Texte incrusté |
|---|---|---|---|
| 0-3 | Lanternes, ouverture | Relancer le jeu : fondu, logo qui tombe, boutons qui glissent | Your main menu, alive |
| 3-10 | Lanternes | Cercle lent avec la souris, survol des 5 boutons, 2 clics dans le ciel (attendre une salve de feux) | Parallax · particles · mouse effects |
| 10-17 | `>` puis Pluie de néons | Attendre la foudre (toutes les 4 s), souris sur le dirigeable et les enseignes | Animated sprites · additive light |
| 17-23 | `>` puis Îles du ciel | Balayer de gauche à droite | One JSON file per screen |
| 23-31 | En jeu, F7 | Déplacer 2 éléments (aimantation), changer une taille, masquer, annuler (Ctrl+Z), Save | Players arrange the HUD |
| 31-38 | JSON en direct | Copier `video-extras/welcome.json` dans `config/proscenium/elements/`, F3+T ; changer le texte ou la couleur, F3+T | No Java needed |
| 38-43 | Retour au menu Lanternes | Souris immobile à droite | Proscenium · NeoForge 1.21.1 · MIT |

## Vidéo 2, le tutoriel JSON (2 à 3 min, facultative)
1. Dossier vide, coller un élément minimal (texte `{x} {y} {z}`), F3+T.
2. Ajouter une barre de vie, puis une image, puis un objet : un F3+T à chaque fois.
3. Ajouter un `when` (vie < 7), montrer avec `/damage @s 15`.
4. F7 pour placer et sauvegarder.
5. Casser volontairement un champ : montrer le message dans `logs/latest.log`.
6. Menu : dans le pack, changer un `scrollX` ou un `count` de `showcase/aurora.json`, F3+T, `>` puis `<` pour relire.

## Plans de HUD (commandes dans `commands.txt`)
- Biome : `/locate biome minecraft:cherry_grove`, la carte du haut change de nom, couleur et icône.
- Dégâts : `/damage @s 15` affiche l'alerte ; la soigner ensuite.
- Sous l'eau : jauge de souffle. Nether : bandeau dédié. Tourner sur soi : la boussole.
- `Vials` est masqué par défaut : l'activer dans F7 devant la caméra.

## GIF (4 s, 12 à 15 IPS, 720 px de large)
Ouverture du menu Lanternes, foudre sur les néons, déplacement d'un élément dans F7.
`ffmpeg -ss 0 -t 4 -i clip.mp4 -vf "fps=15,scale=720:-1:flags=neighbor,split[a][b];[a]palettegen[p];[b][p]paletteuse" menu.gif`
(ffmpeg n'a pas été trouvé dans le PATH : l'installer, ou utiliser ScreenToGif.)

## Montage et mise en ligne
- Coupes franches ou fondus de 0,3 s ; commencer sur les lanternes ; musique libre de droits.
- Texte en anglais, en bas à droite pour les menus (les boutons sont à gauche).
- YouTube publique, intégrée en tête de description CurseForge et Modrinth, sous les 2 ou 3 GIF.
- Régler les liens Source et Wiki du projet CurseForge.
- Ne pas filmer Abysse. Les annonces à l'écran demandent un mod Java de démonstration : non fait.

## Régénérer
`python publishing/video/make_pack.py` puis `python publishing/video/install.py "D:\Jeux\curseforge\Instances"`.
