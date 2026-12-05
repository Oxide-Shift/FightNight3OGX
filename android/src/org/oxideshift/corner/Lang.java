package org.oxideshift.corner;

import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Fight Setup's languages: English and French (the two languages the European disc carries). The launcher follows
 *  the device language unless the player picks one (Settings -> Language); the game's own text follows the
 *  launcher unless set apart, and only a European disc has French text. English strings are the keys, so any text
 *  without a translation simply stays English. French copy written for the project, not yet checked by a native
 *  speaker. */
final class Lang {
    static final String KEY="launcherLanguage", GAME_KEY="gameLanguage";
    static final String AUTO="auto", EN="en", FR="fr";
    /** Xbox dashboard language numbers (XC_LANGUAGE) the runtime passes to the game. */
    static final int XBOX_ENGLISH=1, XBOX_FRENCH=4;
    private Lang(){}

    /** The device's own language, reduced to the two the launcher speaks. */
    static String device(){return FR.equals(Locale.getDefault().getLanguage())?FR:EN;}
    /** The launcher's language: the player's pick, or the device's. */
    static String launcher(SharedPreferences prefs){
        int v=prefs.getInt(KEY,0);   // 0 device, 1 English, 2 French
        return v==1?EN:v==2?FR:device();
    }
    /** The game's text language: its own pick, or the launcher's. Only a European disc can show French. */
    static String game(SharedPreferences prefs,boolean europeanDisc){
        if(!europeanDisc)return EN;
        int v=prefs.getInt(GAME_KEY,0);   // 0 same as the launcher, 1 English, 2 French
        return v==1?EN:v==2?FR:launcher(prefs);
    }
    static int xbox(String code){return FR.equals(code)?XBOX_FRENCH:XBOX_ENGLISH;}
    /** For classes that hold only a Context (dialogs, update offer, crash preview). */
    static String tr(android.content.Context c,String english){
        return tr(launcher(c.getSharedPreferences("fight-setup",android.content.Context.MODE_PRIVATE)),english);
    }

    static String tr(String code,String english){
        if(english==null || !FR.equals(code))return english;
        String fr=FRENCH.get(english);
        return fr==null?english:fr;
    }
    /** Worker and progress text with numbers in it: translate the words, keep the counts, French decimal commas. */
    static String counts(String code,String english){
        if(english==null || english.isEmpty() || !FR.equals(code))return english;
        String s=english;
        for(String[] w:UNITS)s=s.replace(w[0],w[1]);
        return s.replaceAll("(\\d)\\.(\\d)","$1,$2");
    }
    static boolean translated(String english){return FRENCH.containsKey(english);}

    private static final String[][] UNITS={
        {"Installing disc files","Installation des fichiers du disque"},
        {" GiB copied"," Gio copiés"},{" GiB unpacked"," Gio décompressés"},{" GiB read"," Gio lus"},
        {" MiB copied"," Mio copiés"},{" MiB unpacked"," Mio décompressés"},{" MiB read"," Mio lus"},{" MiB"," Mio"},
        {" files"," fichiers"},{" functions"," fonctions"},{" units"," unités"},
        {"Stage 1 of 4 · Prepare","Étape 1 sur 4 · Préparation"},{"Stage 2 of 4 · Translate","Étape 2 sur 4 · Traduction"},
        {"Stage 3 of 4 · Compile","Étape 3 sur 4 · Compilation"},{"Stage 4 of 4 · Finish","Étape 4 sur 4 · Finition"},
        {"% of Prepare"," % de Préparation"},{"% of Translate"," % de Traduction"},{"% of Compile"," % de Compilation"},
        {"% of Finish"," % de Finition"},{"% of Copy"," % de la copie"},{"% of Unpack"," % de la décompression"},
        {"% of Read"," % de la lecture"},{"% of this step"," % de cette étape"},
        };

    private static final Map<String,String> FRENCH=new HashMap<>();
    private static void fr(String en,String fr){FRENCH.put(en,fr);}
    static {
        // Fight Setup
        fr("FIGHT SETUP","PRÉPARATION DU COMBAT");
        fr("Fight setup","Préparation du combat");
        fr("Install your original Xbox disc","Installez votre disque Xbox original");
        fr("Original Xbox Fight Night Round 3  ·  ISO, ZIP or 7z","Fight Night Round 3 sur Xbox original  ·  ISO, ZIP ou 7z");
        fr("Keep Fight Setup open while it works. Settings stay available below.","Gardez la préparation du combat ouverte pendant le travail. Les réglages restent disponibles plus bas.");
        fr("Xbox disc ready","Disque Xbox prêt");
        fr("Xbox disc ready · Controller required: connect one to play","Disque Xbox prêt · Manette requise : branchez-en une pour jouer");
        fr("Installing your disc","Installation de votre disque");
        fr("Preparing the game on this device","Préparation du jeu sur cet appareil");
        fr("ENTER THE RING","MONTER SUR LE RING");
        fr("CHOOSE DISC FILE","CHOISIR LE FICHIER DU DISQUE");
        fr("PREPARE GAME","PRÉPARER LE JEU");
        fr("RESUME BOUT","REPRENDRE LE COMBAT");
        fr("STARTUP DETAILS","DÉTAILS DU DÉMARRAGE");
        fr("REPAIR DISC INSTALLATION","RÉPARER L'INSTALLATION DU DISQUE");
        fr("End session","Terminer la session");
        fr("Check for updates","Rechercher des mises à jour");
        fr("Open scorecard","Ouvrir la feuille de pointage");
        fr("Settings","Réglages");
        fr("Graphics, controller buttons, saves and privacy.","Graphismes, boutons de la manette, sauvegardes et confidentialité.");
        fr("LANGUAGE","LANGUE");
        fr("Launcher language","Langue du lanceur");
        fr("Game language","Langue du jeu");
        fr("Device language","Langue de l'appareil");
        fr("Same as the launcher","Comme le lanceur");
        fr("English","English");
        fr("Français","Français");
        fr("The US disc has English text only.","Le disque américain est uniquement en anglais.");
        fr("FRAME RATE","IMAGES PAR SECONDE");
        fr("VSync  On","VSync  activée");
        fr("VSync  Off","VSync  désactivée");
        fr("GRAPHICS QUALITY","QUALITÉ GRAPHIQUE");
        fr("Low","Basse");fr("Medium","Moyenne");fr("High","Haute");
        fr("Frame rate","Images par seconde");fr("Graphics quality","Qualité graphique");
        fr("Resolution","Résolution");fr("Fit screen","Adapter à l'écran");fr("900p upscaled","900p agrandi");
        fr("Aspect ratio","Format d'image");fr("16:9 widescreen","16:9 écran large");fr("4:3 original","4:3 d'origine");
        fr("Advanced graphics","Graphismes avancés");
        fr("Renderer","Rendu");fr("Software (480p)","Logiciel (480p)");
        fr("Vulkan (general shaders)","Vulkan (shaders génériques)");fr("Vulkan (shared GPU frames)","Vulkan (images GPU partagées)");
        fr("Companion display","Écran compagnon");
        fr("Use second screen when available","Utiliser le second écran s'il existe");
        fr("Use main screen only","Écran principal uniquement");
        fr("Edge smoothing (2× MSAA)","Lissage des contours (MSAA 2×)");
        fr("Show FPS counter","Afficher le compteur d'images");
        fr("Pipelined frames (experimental: smoother video, +1 frame delay, can make commentary choppy)",
           "Images en pipeline (expérimental : vidéo plus fluide, +1 image de délai, peut hacher les commentaires)");
        fr("Launcher animations","Animations du lanceur");
        fr("Off","Désactivées");fr("30 FPS","30 i/s");fr("45 FPS","45 i/s");fr("60 FPS","60 i/s");fr("Full (screen rate)","Maximum (fréquence de l'écran)");
        fr("Save & sound","Sauvegardes et son");
        fr("Import Xbox save","Importer une sauvegarde Xbox");
        fr("Export save","Exporter la sauvegarde");
        fr("Use default save","Utiliser la sauvegarde par défaut");
        fr("Menu music","Musique des menus");
        fr("Choose save backup folder","Choisir le dossier de sauvegarde");
        fr("Automatic backups · Downloads / Fight Night Round 3","Sauvegardes automatiques · Téléchargements / Fight Night Round 3");
        fr("Controller rumble","Vibrations de la manette");fr("Light","Légères");fr("Full","Maximum");
        fr("Controller buttons","Boutons de la manette");
        fr("Privacy","Confidentialité");
        fr("Anonymous player count","Comptage anonyme des joueurs");
        fr("While the app is open, it tells the project server every 5 minutes that a copy is running: a random "
                +"install ID, the app and Android versions, the device type (Thor, phone, tablet…), the device's maker and model, the language and whether the game is running. "
                +"No name, account, location or saves.",
           "Quand l'application est ouverte, elle signale toutes les 5 minutes au serveur du projet qu'une copie fonctionne : "
                +"un identifiant d'installation aléatoire, les versions de l'application et d'Android, le type d'appareil (Thor, téléphone, tablette…), "
                +"la marque et le modèle de l'appareil, la langue et si le jeu tourne. Aucun nom, compte, lieu ni sauvegarde.");
        // Progress bay
        fr("Working","En cours");
        fr("Opening disc file","Ouverture du fichier du disque");
        fr("Reading 7z archive","Lecture de l'archive 7z");fr("Reading ZIP archive","Lecture de l'archive ZIP");
        fr("Unpacking the disc image","Décompression de l'image du disque");
        fr("Copying disc","Copie du disque");fr("Verifying the disc","Vérification du disque");
        fr("Installing disc files","Installation des fichiers du disque");
        fr("Preparing compiler tools","Préparation des outils de compilation");
        fr("Reading the Xbox executable","Lecture de l'exécutable Xbox");
        fr("Finding game functions","Recherche des fonctions du jeu");
        fr("Identifying game and library code","Identification du code du jeu et des bibliothèques");
        fr("Analyzing functions","Analyse des fonctions");
        fr("Translating Xbox functions","Traduction des fonctions Xbox");
        fr("Writing translated functions","Écriture des fonctions traduites");
        fr("Applying game fixes","Application des correctifs du jeu");
        fr("Preparing compiler headers","Préparation des en-têtes du compilateur");
        fr("Reusing the compiled game","Réutilisation du jeu compilé");
        fr("Resuming the saved compile","Reprise de la compilation enregistrée");
        fr("Retrying an interrupted unit","Nouvel essai d'une unité interrompue");
        fr("Compiling the game","Compilation du jeu");
        fr("Linking the game library","Assemblage de la bibliothèque du jeu");
        fr("Saving the prepared game","Enregistrement du jeu préparé");
        fr("Checking the prepared game","Vérification du jeu préparé");
        fr("GAME READY","JEU PRÊT");
        fr("Game ready","Jeu prêt");
        fr("PREPARE","PRÉPARATION");fr("TRANSLATE","TRADUCTION");fr("COMPILE","COMPILATION");fr("FINISH","FINITION");
        // Rotate card
        fr("TURN YOUR DEVICE","TOURNEZ VOTRE APPAREIL");fr("SIDEWAYS","À L'HORIZONTALE");
        fr("Fight Night plays in landscape.","Fight Night se joue à l'horizontale.");
        fr("Rotate your phone, or make this window wider.","Tournez votre téléphone ou élargissez cette fenêtre.");
        fr("Show setup anyway","Afficher la préparation quand même");
        fr("Turn your device sideways. Fight Night plays in landscape.","Tournez votre appareil à l'horizontale. Fight Night se joue à l'horizontale.");
        // Launcher notes and dialogs
        fr("Opening Xbox ISO","Ouverture de l'ISO Xbox");
        fr("Opening the installed disc","Ouverture du disque installé");
        fr("Starting original Xbox","Démarrage de la Xbox d'origine");
        fr("Default save selected","Sauvegarde par défaut sélectionnée");
        fr("Imported save selected","Sauvegarde importée sélectionnée");
        fr("Save exported for hakuX","Sauvegarde exportée pour hakuX");
        fr("Save backup folder ready","Dossier de sauvegarde prêt");
        fr("Checking save backup folder","Vérification du dossier de sauvegarde");
        fr("Looking for Fight Night saves","Recherche des sauvegardes Fight Night");
        fr("Preparing save export","Préparation de l'export de la sauvegarde");
        fr("Exporting save","Export de la sauvegarde");
        fr("Retrying Vulkan with general shaders","Nouvel essai de Vulkan avec des shaders génériques");
        fr("Choose your original Xbox ISO, ZIP or 7z to install Fight Night.","Choisissez votre ISO, ZIP ou 7z Xbox original pour installer Fight Night.");
        fr("The Vulkan renderer couldn't start with this device's older graphics driver. Switched to Software (480p): tap Enter the ring to play.",
           "Le rendu Vulkan n'a pas pu démarrer avec l'ancien pilote graphique de cet appareil. Passage en rendu logiciel (480p) : touchez Monter sur le ring pour jouer.");
        fr("This device's graphics driver can't run the Vulkan renderer (it needs Vulkan 1.3). Switched to Software (480p): tap Enter the ring to play.",
           "Le pilote graphique de cet appareil ne peut pas utiliser le rendu Vulkan (Vulkan 1.3 requis). Passage en rendu logiciel (480p) : touchez Monter sur le ring pour jouer.");
        fr("The selected renderer did not produce an advancing picture. Open Advanced graphics to choose another renderer.",
           "Le rendu choisi n'a pas produit d'image qui avance. Ouvrez Graphismes avancés pour choisir un autre rendu.");
        fr("The graphics driver reset and the game stopped. Your saves are safe. Start the game again; if it repeats, choose another renderer in Advanced graphics.",
           "Le pilote graphique a redémarré et le jeu s'est arrêté. Vos sauvegardes sont intactes. Relancez le jeu ; si cela se reproduit, choisissez un autre rendu dans Graphismes avancés.");
        fr("Prepared game integrity check failed. Tap Prepare game to rebuild it from your installed disc.",
           "La vérification du jeu préparé a échoué. Touchez Préparer le jeu pour le reconstruire à partir du disque installé.");
        fr("End this game session?","Terminer cette session de jeu ?");
        fr("Cancel","Annuler");fr("Later","Plus tard");fr("OK","OK");fr("Download","Télécharger");
        fr("Where should we back up your career?","Où sauvegarder votre carrière ?");
        fr("Choose a folder you can find after reinstalling. Each profile gets its own backup folder. On a fresh install, we’ll restore your most recent career from here.",
           "Choisissez un dossier que vous retrouverez après une réinstallation. Chaque profil a son propre dossier. Lors d'une nouvelle installation, nous restaurerons d'ici votre carrière la plus récente.");
        fr("Choose folder","Choisir un dossier");
        fr("Import a Fight Night save","Importer une sauvegarde Fight Night");
        fr("Choose ZIP","Choisir un ZIP");fr("Find in export folder","Chercher dans le dossier d'export");
        fr("Find an exported save","Trouver une sauvegarde exportée");fr("Change folder","Changer de dossier");
        fr("Choose a Fight Night save","Choisir une sauvegarde Fight Night");
        fr("Save import failed","Échec de l'import de la sauvegarde");
        fr("Bring your career?","Importer votre carrière ?");fr("Choose save ZIP","Choisir le ZIP de sauvegarde");fr("Find in folder","Chercher dans un dossier");
        fr("Send crash report?","Envoyer le rapport de plantage ?");fr("Disc import failed","Échec de l'import du disque");
        fr("Send these technical details to the FightNight3OGX project server?","Envoyer ces détails techniques au serveur du projet FightNight3OGX ?");
        fr("Report a problem","Signaler un problème");fr("What went wrong in the last game?","Qu'est-ce qui n'allait pas dans la dernière partie ?");
        fr("Sound","Son");fr("Graphics","Graphismes");fr("Controls","Commandes");fr("Speed or stutter","Lenteur ou saccades");
        fr("Something else","Autre chose");fr("Send problem report?","Envoyer le signalement ?");
        fr("Tell us what happened (optional)","Dites-nous ce qui s'est passé (facultatif)");
        fr("A few words help find the problem. Please don't include your name, e-mail or other personal details.",
           "Quelques mots aident à trouver le problème. N'indiquez pas votre nom, votre e-mail ni d'autres informations personnelles.");
        fr("What happened? For example: the punches and crowd went quiet in round 3.",
           "Que s'est-il passé ? Par exemple : les coups et le public se sont tus au round 3.");
        fr("Skip note","Pas de note");fr("Continue","Continuer");fr("Your note","Votre note");
        fr("Enjoying Fight Night Round 3 OGX?","Vous aimez Fight Night Round 3 OGX ?");
        fr("Rate it on Recompa: give it stars and say how it runs on your device (Perfect, Playable with issues or Doesn't work). It takes a few seconds and opens in your browser.",
           "Notez-le sur Recompa : donnez-lui des étoiles et dites comment il tourne sur votre appareil (Perfect, Playable with issues ou Doesn't work). Cela prend quelques secondes et s'ouvre dans votre navigateur.");
        fr("Rate it on Recompa","Noter sur Recompa");fr("Not now","Plus tard");fr("Don't ask again","Ne plus demander");
        fr("Send these details about your last game to the FightNight3OGX project server?",
           "Envoyer ces détails sur votre dernière partie au serveur du projet FightNight3OGX ?");
        fr("Send these diagnostics to the FightNight3OGX project server?","Envoyer ces diagnostics au serveur du projet FightNight3OGX ?");
        fr("Copy details","Copier les détails");fr("More options","Plus d'options");fr("Skip","Ignorer");fr("Send","Envoyer");
        fr("Send report","Envoyer le rapport");fr("Choose another file","Choisir un autre fichier");fr("Prepare game","Préparer le jeu");
        fr("Checking installed game files","Vérification des fichiers du jeu installé");
        fr("Reading your installed game to compare it with the tested USA disc. You can review the result before sending.",
           "Lecture du jeu installé pour le comparer au disque américain testé. Vous pourrez vérifier le résultat avant l'envoi.");
        fr("Check installed game files","Vérifier les fichiers du jeu installé");
        fr("%s is available","%s est disponible");
        fr("Session ended","Session terminée");
        fr("Expanded","Ouvert");fr("Collapsed","Fermé");
        fr("Software renderer","Rendu logiciel");fr("Nearest-neighbor scaling","Mise à l'échelle au plus proche");
        fr("edge smoothing off","lissage des contours désactivé");fr("Sharpened image","Image accentuée");
        fr("4\u00d7 filtering","filtrage 4\u00d7");fr("Linear scaling","Mise à l'échelle linéaire");fr("2\u00d7 filtering","filtrage 2\u00d7");
        fr("2\u00d7 MSAA","MSAA 2\u00d7");fr("Experimental shared presentation","Présentation partagée expérimentale");
    }
}