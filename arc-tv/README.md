# Soundbar ARC na Philipsie 65PUS7304/12

## Obsługa pilotem

Zostaw Samsung HW-N950 podłączony do HDMI 1. Jeśli dźwięk działa, nic nie trzeba robić. Po zwykłym włączeniu pilotem daj zestawowi około minuty. Po pełnym restarcie Androida poczekaj około trzech minut, ponieważ system później uruchamia aplikację. Po zakończeniu kontroli można wyłączyć sam soundbar jego pilotem. Aplikacja nie będzie go wtedy ponownie budzić aż do kolejnego włączenia telewizora.

W **CleanYourTV Home** wybierz ikonę siatki na górze, a potem **Soundbar ARC**. Zobaczysz czas i wynik ostatniej kontroli. **Wyłącz sprawdzanie** zatrzymuje usługę i wyłącza jej autostart. **Włącz sprawdzanie** przywraca oba. **Zamknij** zamyka tylko ekran aplikacji. Jeśli podczas pierwszych kilkudziesięciu sekund celowo wyłączysz Samsunga jego pilotem, TV może go ponownie włączyć.

Przy braku dźwięku mimo aktywnego ARC wykonaj [próbę stereo](../README.md#hdmi-arc). TV nie przekazuje informacji, czy z głośników faktycznie słychać program. Aplikacja nie korzysta z mikrofonu, internetu, usług dostępności ani ADB podczas pracy.

## Kiedy aplikacja podejmuje próbę

1. Nasłuchuje zdarzeń wybudzenia. Pierwszy odczyt wykonuje po 20 sekundach od wybudzenia lub uruchomienia usługi na włączonym TV. Sprawdza włączony ekran, ustawienie systemu audio, EasyLink, port, sygnaturę urządzenia Samsung i wyjście multimediów. Przy zgodnym ARC kończy pracę bez wysyłania żądania.
2. Wymaga dwóch kolejnych odczytów w odstępie około 6 sekund, które wskazują głośniki TV, wyłączony tryb systemu audio i nadal wybraną obsługę HDMI. Działa zarówno przy zestawionym, jak i zerwanym ARC. Jeśli w ustawieniach TV świadomie wybrano głośniki, system audio jest wyciszony, aktywne jest inne wyjście albo zniknął odbiornik CEC, warunek nie jest spełniony.
3. Wysyła najwyżej jedną prośbę do systemu na wybudzenie. Nie zapisuje ustawień, nie wyłącza EasyLink i nie zmienia głośności ani formatu. Może włączyć soundbar, który wróci do własnej głośności. Po żądaniu sprawdza trasę do dwóch razy. Budżet to najwyżej cztery odczyty przed żądaniem i dwa po, łącznie do 65 sekund. Uśpienie przerywa sprawdzanie.
4. Usługa pierwszoplanowa oczekuje na zdarzenia. Po zakończeniu kontroli nie odpytuje telewizora w pętli. Zapamiętuje lokalnie stan przełącznika, identyfikator obsłużonego wybudzenia, wynik i czas ostatniej kontroli. Raporty systemowe pozostają w pamięci na czas odczytu.

Wariant jest przeznaczony wyłącznie dla **TPM191E / PH9M_EA_5599**, Android 12, kompilacja 4215, firmware przy uruchomieniu projektu TPM191E_R.211.000.103.000. Zmiana kompilacji, portu albo formatu raportu może spowodować pominięcie naprawy. Po aktualizacji sprawdź stan w aplikacji.

## Wyniki na telewizorze z 23 grudnia 2026

| Próba | Co potwierdzono |
| --- | --- |
| Wybranie głośników po stronie TV | Po wyłączeniu trybu systemu audio preferencja HDMI zmieniła się na 0. Aplikacja pominęła próbę. Przywrócono preferencję i ARC. |
| Wyłączenie tylko Samsunga | O 12:11:32 TV przeszedł na głośniki, zachowując preferencję HDMI. O 12:11:42 uruchomiono jednorazową próbę w wersji testowej aplikacji przez ADB. TV wysłał żądanie do Samsunga. Do 12:11:48 wróciły ARC i wyjście na HDMI. Użytkownik potwierdził dźwięk. Docelowy APK nie zawiera wejścia testowego. |
| Wybudzenie pilotem przy odłączonym ADB | Samsung wrócił i grał. O 12:17:47 aplikacja widziała sprawne ARC, więc niczego nie zmieniła. |
| Restart Androida z zainstalowaną wersją 1.1 | O 12:19:14 zlecono restart. ARC wróciło o 12:20:10. Android sam uruchomił `BootReceiver` o 12:21:40. O 12:22:01 usługa zapisała kontrolę dla nowego rozruchu. Uprawnienie DUMP i włączone sprawdzanie przetrwały restart. |
| Kolejne wybudzenie wersji 1.1 | Około 12:23:12 TV wyszedł z czuwania. Między 12:23:15 a 12:23:22 urządzenia uzgodniły ARC. O 12:23:34 usługa zakończyła nową kontrolę bez wysyłania żądania. Użytkownik potwierdził powrót dźwięku. Po teście Home sprawdzono ponownie trasę z tunera do HDMI ARC. |

Próby potwierdziły osobno mechanizm przywracania dźwięku i samoczynne uruchamianie kontroli. Podczas testowanych wybudzeń połączenie wracało przed pierwszym odczytem. Nie zaobserwowano jeszcze samoczynnego ponowienia przy utrzymującej się awarii w wersji 1.1. Pełny restart Androida wykonano programowo, bez odcinania zasilania z gniazdka. Nie testowano czuwania przez całą noc.

Po restarcie działająca usługa zajmowała od ok. 4,6 do 10,9 MiB pamięci PSS w pojedynczych odczytach. Zainstalowany APK i zachowana lokalnie kopia mają SHA-256 `b5da706582ca5be2747f2a0db935721acbf6b7a564ca783203afeb87172677e8`.

## Instalacja i aktualizacja

Wersję na TV zbudowano z JDK 21, Android SDK Platform 31, Build Tools 36.0.0 oraz narzędziami `zip` i `openssl`. Lokalna kompilacja i weryfikacja podpisu powiodły się też z JDK 27. Ustaw `JAVA_HOME` i `ANDROID_HOME`. Wykonaj z katalogu repozytorium. Pierwsze polecenie uruchamia tylko testy na JVM. Drugie powtarza testy i tworzy podpisany plik APK. Żadne nie łączy się z telewizorem.

```sh
sh arc-tv/build.sh test
sh arc-tv/build.sh
```

Klucz i hasło do prywatnych kompilacji trzymaj poza repozytorium. Domyślna lokalizacja to `~/.local/state/android-tv-philips/arc-tv`. Na komputerze użytym do instalacji wskazuje ona na zachowany katalog podpisu. Jeśli przeniesiesz go w inne miejsce, ustaw `ARC_KEY_DIR` przed kompilacją. Różne klucze wykluczają aktualizację w miejscu.

Na tym komputerze zachowano tam również oba zainstalowane APK i sumy ich plików. Aby sprawdzić kopie, wykonaj poniższe polecenie. Nie udostępniaj całego katalogu, bo zawiera prywatne klucze.

```sh
(cd "$HOME/.local/state/android-tv-philips/arc-tv" && shasum -a 256 -c SHA256SUMS)
```

Po [połączeniu przez ADB](../README.md) zainstaluj sprawdzony APK i nadaj uprawnienie tylko tej aplikacji. **DUMP** pozwala czytać szeroki zakres diagnostyki systemowej. Aplikacja odczytuje wyłącznie `power`, `hdmi_control` i `audio`. Oprócz tego deklaruje `RECEIVE_BOOT_COMPLETED` i `FOREGROUND_SERVICE`.

```sh
adb -s "$TV" install --no-incremental -r --user 0 arc-tv/build/Soundbar-ARC.apk
adb -s "$TV" shell pm grant --user 0 pl.dom.arc android.permission.DUMP
adb -s "$TV" shell am start -n pl.dom.arc/.MainActivity
```

Po pierwszej instalacji pilotem wybierz **Włącz sprawdzanie**. Po aktualizacji aplikacja respektuje poprzedni wybór. Wymuszenie zatrzymania w systemie może uniemożliwić autostart do czasu ponownego otwarcia aplikacji.

```sh
adb -s "$TV" shell dumpsys activity service pl.dom.arc/.ArcService
adb disconnect "$TV"
```

`enabled=true checking=false` po zakończeniu próby oznacza oczekiwanie na wybudzenie. `lastWake` składa się z licznika startów Androida i czasu ostatniego wybudzenia w milisekundach od startu według usługi zasilania. Po zakończeniu instalacji można wyłączyć debugowanie. Aby cofnąć dostęp, najpierw wyłącz sprawdzanie i użyj `adb -s "$TV" shell pm revoke --user 0 pl.dom.arc android.permission.DUMP`. Można też odinstalować samą aplikację w ustawieniach Android TV.

## Technika

Zobacz [źródła Androida 12 i ograniczenia producenta](../ARC-android-12.md). Skrypt [arc.py](../arc.py) jest niezależnym narzędziem serwisowym. Sprawdza też trasę sprzętową tunera. Na tym urządzeniu aplikacja z samym DUMP nie otrzymała dostępu do raportu `media.audio_policy`, dlatego porównuje flagi systemu audio z wyjściem `STREAM_MUSIC`. Taki odczyt jest możliwy również na ekranie głównym.
