# PatinApp - app Android (APK)

Aquest paquet conté:
- L’app web (`index.html` i altres): la que ja tens a GitHub Pages.
- La carpeta `android`: l’app nativa, que grava el GPS amb la pantalla apagada.
- `.github/workflows/apk.yml`: fa que GitHub compili l’APK gratis cada vegada que hi pugis canvis.

## 1. Puja els fitxers al repositori (millor des d’un ordinador)
1. Descomprimeix el ZIP.
2. Al repositori `patinet` de GitHub: “Add file” > “Upload files”.
3. Arrossega-hi **tot el contingut** de la carpeta descomprimida, carpetes incloses (`android` i `.github`), i prem “Commit changes”.

Si la carpeta `.github` no es puja (alguns sistemes amaguen les carpetes que comencen per punt):
1. “Add file” > “Create new file”.
2. Com a nom, escriu exactament `.github/workflows/apk.yml`.
3. Enganxa-hi el contingut del fitxer `apk.yml` i prem “Commit changes”.

## 2. Espera que es compili
1. Pestanya “Actions” del repositori: hi veuràs “Compila l’APK” en marxa (uns 5 minuts).
2. Quan surti el ✓ verd, l’APK ja és a “Releases”.

## 3. Instal·la l’APK al mòbil
1. Obre `https://github.com/EL-TEU-USUARI/patinet/releases/latest` al mòbil.
2. Toca `PatinApp.apk` per baixar-la i obre-la.
3. Android et demanarà permís per instal·lar apps d’aquesta font: accepta-ho.
4. En obrir l’app, permet la **ubicació** (“Mentre s’utilitza l’app”) i les **notificacions**.
5. A la pestanya “Dades”, prem “Desactiva l’optimització de bateria”.
   En mòbils Xiaomi, Redmi o POCO, també: Configuració > Aplicacions > PatinApp > Estalvi de bateria > “Sense restriccions”.

## 4. Passa-hi les dades de la versió web
1. A l’app web (Chrome): Dades > “Exporta-ho tot (JSON)”.
2. A l’APK: Dades > “Restaura una còpia” i tria el fitxer de la carpeta Baixades.

## Ús
- Prem “Comença” i ja pots apagar la pantalla. Mentre grava, hi ha una notificació fixa.
- En tornar a obrir l’app, s’hi afegeixen tots els punts gravats amb la pantalla apagada.
- Els fitxers exportats (GPX, CSV, JSON) es desen a la carpeta Baixades del mòbil.

## Noves versions
Cada vegada que puges canvis a GitHub, es genera una APK nova a “Releases”. Instal·la-la per sobre de l’anterior i les dades es mantenen.
