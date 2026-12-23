# CleanYourTV 3.8 na Philipsie 65PUS7304/12

**Domek na pilocie otwiera CleanYourTV Home.** Po restarcie Philips może od razu pokazać ostatnio oglądany program. W tym przypadku też wystarczy nacisnąć domek. Używamy [źródeł z 2e51b292](https://github.com/Gathin23/cleanyourtv/tree/2e51b2920d3c1162cdc1cbbcb760ff745a34e29a) na [licencji MIT](LICENSE) z dwiema lokalnymi poprawkami.

## Obsługa i powrót

Pierwszy kafelek otwiera telewizję naziemną, a ostatni w trzecim rzędzie wywołuje listę kanałów Philipsa. Pomiędzy nimi jest 10 aplikacji domowników. Ikona siatki na górze otwiera bibliotekę, m.in. Sklep Play i [Soundbar ARC](../arc-tv/README.md). **Wstecz** zamyka bibliotekę. Na ekranie startowym nie zamyka launchera. Przytrzymanie **OK** na kafelku daje dostęp do opcji przenoszenia i usunięcia skrótu z ekranu głównego.

### Jak wrócić do Google

**Przed usunięciem CleanYourTV Home włącz Android TV Home i sprawdź domek.** W ustawieniach Androida przejdź do **Aplikacje → Zobacz wszystkie aplikacje**. Poszukaj **Android TV Home** w wyłączonych aplikacjach lub w **Pokaż aplikacje systemowe** i wybierz **Włącz**. Naciśnij domek. Jeśli pojawi się wybór, wskaż ekran Google na stałe. Zachowano jego dane. Jeśli menu nie udostępnia tej opcji lub domek nadal otwiera CleanYourTV, użyj ADB.

Po [połączeniu z TV](../README.md) przywróć oryginalny stan pakietu i domyślny ekran. Sprawdź każdy wynik przed kolejnym poleceniem.

```sh
adb -s "$TV" shell pm default-state --user 0 com.google.android.tvlauncher
adb -s "$TV" shell cmd package set-home-activity --user 0 com.google.android.tvlauncher
adb -s "$TV" shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

Oczekiwany wynik to `com.google.android.tvlauncher/.MainActivity`. Sprawdź go jeszcze fizycznym przyciskiem. CleanYourTV Home może pozostać zainstalowany. Powrót do Google nie wymaga zmiany ustawień ARC.

### Co zmieniono na tym egzemplarzu

- [Pierwsza poprawka](preview.patch) wprowadza układ Philipsa, bibliotekę i ograniczone animacje. Samodzielnie buduje wariant testowy `com.gathin.tvhome.preview`, który nie obsługuje domku. Ten wariant został na TV wyłączony, aby uniknąć dwóch podobnych ikon.
- [Druga poprawka](home.patch) przywraca obsługę Home i przycisku Wstecz. Wariant użytkowy ma pakiet `com.gathin.tvhome.philips`. Oba warianty deklarują tylko odczyt stanu sieci i Wi-Fi. Nie mają uprawnień do internetu, lokalizacji ani zapisu ustawień systemowych. Nie instalowano usług dostępności.
- Po wybraniu roli Home dla CleanYourTV przycisk nadal otwierał Google. System przyznał Google priorytet 2, a nowemu ekranowi 0. Zablokował wyłączenie pojedynczej aktywności Google, dlatego wyłączono cały pakiet `com.google.android.tvlauncher` dla użytkownika 0. Nie usuwano danych.

### Ponowna instalacja na tym samym Philipsie

Zacznij z działającym ekranem Google. Po instalacji otwórz CleanYourTV i sprawdź dostęp do ustawień, biblioteki i tunera. Przed zmianą domyślnego ekranu upewnij się, że możesz wykonać powyższe polecenia przywracania.

```sh
adb -s "$TV" install --no-incremental -r --user 0 "$HOME/.local/state/android-tv-philips/arc-tv/CleanYourTV-3.8-Home.apk"
adb -s "$TV" shell am start -W -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -n com.gathin.tvhome.philips/com.gathin.tvhome.MainActivity
adb -s "$TV" shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

Jeśli lista zawiera `com.gathin.tvhome.philips/com.gathin.tvhome.MainActivity` i test ekranu się powiódł, ustaw go jako Home.

```sh
adb -s "$TV" shell cmd package set-home-activity --user 0 com.gathin.tvhome.philips
adb -s "$TV" shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

**Tylko gdy po tej zmianie domek nadal otwiera Google** i nowy ekran działa jako aplikacja, można powtórzyć obejście dla tego firmware. Zachowaj połączenie z ADB do zakończenia testu przyciskiem na pilocie. Jeśli Home nie otwiera CleanYourTV, od razu przywróć Google.

```sh
adb -s "$TV" shell pm disable-user --user 0 com.google.android.tvlauncher
adb -s "$TV" shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

## Próba na urządzeniu 23 grudnia 2026

W każdej próbie wykonano po trzy pary ruchów prawo/lewo przez ADB z przerwami około 650 ms. Do powtórki pilotem uruchom w katalogu repozytorium `python3 measure_home.py --clean "$TV"` na ekranie CleanYourTV Home. Dla Google pomiń przełącznik, dla historycznej wersji testowej użyj `--preview`. Nie ruszaj zaznaczenia do chwili wyświetlenia instrukcji.

| Ekran | Mediana animacji w kolejnych próbach | Opóźnione klatki łącznie |
| --- | ---: | ---: |
| Android TV Home, skale 0,5× | 260 / 260 ms | 39/141 (27,7%) |
| CleanYourTV, podgląd z ograniczonym ruchem | 120 / 120 ms | 19/69 (27,5%) |
| CleanYourTV Home 3.8 po restarcie | 120 ms | 4/36 (11,1%) |

Warianty CleanYourTV rysowały mniej klatek. Krótsza animacja nie przesądza o szybkości uruchamiania innych aplikacji ani o płynności odtwarzania. Pojedyncza krótka próba po restarcie nie wystarcza do oceny stałego odsetka opóźnionych klatek.

Przed restartem użytkownik potwierdził dźwięk po wejściu w telewizję naziemną i powrót fizycznym przyciskiem Home. Po restarcie Philips wrócił do tunera. Potwierdzono zachowanie roli Home, przejście do CleanYourTV zdarzeniem `KEYCODE_HOME`, a po pomiarze powrót do tunera i jego wyjście na ARC. Nie sprawdzano logowania ani odtwarzania we wszystkich serwisach.

## Profil systemu

`tools/match.py` porównał 187 pakietów po usunięciu Projectivy z 581 listami. Wszystkie 21 pozycji z [profilu TPM191E](https://github.com/Gathin23/cleanyourtv/blob/2e51b2920d3c1162cdc1cbbcb760ff745a34e29a/examples/philips-tpm191e/debloat.txt#L288-L322) było aktywnych. Wśród nich są Prime Video, wyszukiwanie i Android TV Core Services. Profil zakłada inne preferencje, a ostatni etap wymaga odejścia od ekranu Google. Nie zastosowano tej listy. Kontrola `tools/check.py` bez `--fix` potwierdziła domyślny Home Google i poprzednie wyłączenie Alexy. Skrypt instalacyjny projektu zmienia obsługę Home, dlatego do testu użyto samej kompilacji.

## Odtworzenie wariantu

Na macOS użyto JDK 21, Android SDK 34 (platforma i Build Tools 34.0.0), Gradle 8.9 i powłoki zsh. Ustaw JAVA_HOME oraz ANDROID_HOME. Wykonaj z katalogu repozytorium Philipsa. Poniższe polecenia budują aplikację i uruchamiają testy lokalne bez instalacji na urządzeniu.

```sh
(
  set -eu
  patch_file="$PWD/cleanyourtv/preview.patch"
  home_patch="$PWD/cleanyourtv/home.patch"
  work="$(mktemp -d)"
  git clone --no-checkout https://github.com/Gathin23/cleanyourtv.git "$work/source"
  cd "$work/source"
  git checkout --detach 2e51b2920d3c1162cdc1cbbcb760ff745a34e29a
  git apply --check "$patch_file"
  git apply "$patch_file"
  git apply --check "$home_patch"
  git apply "$home_patch"
  mkdir -p launcher/app/src/main/assets/licenses
  cp LICENSE launcher/FONT-LICENSE-OFL.txt launcher/ICONS-LICENSE-FLUENT-EMOJI.txt launcher/app/src/main/assets/licenses/
  cd launcher
  export ANDROID_USER_HOME="$HOME/.local/state/android-tv-philips/arc-tv/launcher-android"
  export GRADLE_USER_HOME="$work/gradle"
  "$JAVA_HOME/bin/java" -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --no-daemon -PlauncherApplicationId=com.gathin.tvhome.philips :app:assembleRelease :app:testReleaseUnitTest
  apk="$PWD/app/build/outputs/apk/release/app-release.apk"
  "$ANDROID_HOME/build-tools/34.0.0/apksigner" verify "$apk"
  "$ANDROID_HOME/build-tools/34.0.0/aapt" dump badging "$apk" | grep -E '^package:|^uses-permission:|^leanback-launchable-activity:'
  printf '%s\n' "$apk"
)
```

Wersja użytkowa przeszła 373 testy jednostkowe. Gradle projektu podpisuje ją kluczem debug z `ANDROID_USER_HOME`. Aby aktualizować aplikację bez usuwania danych, zachowaj prywatny katalog z oryginalnym kluczem poza repozytorium. Nowe środowisko utworzy inny klucz. Do odtworzenia samego podglądu pomiń obie linie `git apply` dotyczące `home_patch` i zmień identyfikator na `com.gathin.tvhome.preview`.

Zachowany APK CleanYourTV Home i zainstalowany na TV plik miały tę samą sumę SHA-256 `b09b1d46f8bec19dd2d75b72e47a7ec760f7d74767ce31392a42e4f6f7aaf3b0`. Suma historycznego podglądu to `3bfd6cd2c278299165f9daf186d9ddba906e82a970d0d65479e5b1b9c0e6673d`. Ponowna kompilacja może zmienić sumę archiwum.
