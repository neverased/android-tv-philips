# Philips 65PUS7304/12 i Samsung HW-N950

**[Instrukcja dla domowników do wydrukowania · PDF, 1 strona A4](Philips-i-Samsung.pdf)**

## Obsługa pilotem

**Domek** otwiera **CleanYourTV Home**. Pierwszy kafelek uruchamia telewizję naziemną. Pozostałe aplikacje są w bibliotece pod ikoną siatki między Wejściami i Ustawieniami. Zachowano Chromecast, Ambilight, aplikacje domowników i dane oryginalnego launchera Google.

**Soundbar ARC** to osobna aplikacja w bibliotece. Pokazuje wynik ostatniej kontroli po wybudzeniu. Można w niej wyłączyć sprawdzanie. Połączenie z komputerem jest potrzebne tylko do instalacji i dodatkowej diagnostyki.

**Po zwykłym włączeniu pilotem** daj zestawowi około minuty. **Po pełnym restarcie Androida** sprawdzenie może odbyć się później. W próbie z 23 grudnia telewizor wrócił do ostatniego programu, połączył się z Samsungiem, a aplikacja potwierdziła połączenie około 2 min 45 s od polecenia restartu. Domek nadal otwierał CleanYourTV.

- [Obsługa, ograniczenia i testy Soundbar ARC](arc-tv/README.md)
- [Powrót do ekranu Google i kompilacja CleanYourTV Home](cleanyourtv/README.md)
- [Co sprawdzić, jeśli mimo aktywnego ARC jest cisza](#hdmi-arc)

## Połączenie serwisowe z komputera

Pomiary wykonano na Androidzie 12, TPM191E_R.211.000.103.000. Użyj Android SDK Platform Tools w zaufanej sieci. Na czas diagnostyki włącz debugowanie USB w opcjach programisty. Wpisz bieżący adres IP telewizora i potwierdź połączenie pilotem, jeśli pojawi się pytanie. Przed przywracaniem ustawień sprawdź model i firmware.

```sh
TV='ADRES_IP_TV:5555'
adb connect "$TV"
adb -s "$TV" shell 'getprop ro.product.model; getprop ro.odm.tpvision.product.swver; df -h /data; grep -E "MemAvailable|SwapFree" /proc/meminfo'
```

## Pamięć podręczna i logi

23 grudnia 2026 użyto systemowej opcji **Pamięć → Wewnętrzna pamięć współdzielona → Dane w pamięci podręcznej**. Po ponownym otwarciu widoku cache zmalał ze 156 do 17 MB. Tuż przed i po czyszczeniu `df -k /data` pokazało odpowiednio 1 336 820 i 1 474 336 KiB wolnego miejsca, czyli przyrost o ok. 134 MiB. Cache odbudowuje się w trakcie używania aplikacji. Pierwsze otwarcie może potrwać dłużej.

Nie używaj `pm clear` do czyszczenia cache. Na tej wersji systemu usuwa również dane aplikacji. Zachowano rotacyjne bufory logcat i 195 wpisów diagnostycznych Android DropBox o łącznym rozmiarze raportowanym ok. 424 KiB. Nie usuwano plików użytkownika.

## Płynność ekranu głównego

Otwórz ekran główny, ustaw zaznaczenie na kafelku, z którego można przejść w prawo, i poczekaj na załadowanie treści. W katalogu repozytorium uruchom skrypt w Pythonie 3.9 lub nowszym. Skrypt tylko odczytuje dane przez ADB. Nie wysyła klawiszy, nie zeruje liczników i nie zapisuje logów.

```sh
python3 measure_home.py --clean "$TV"
```

Po komunikacie wykonaj pilotem trzy pary ruchów prawo/lewo w odstępach około 0,7 s. Po ostatnim ruchu odczekaj sekundę i naciśnij Enter na komputerze. Przy każdej próbie wybieraj ten sam rząd i punkt startowy. Dodatkowe animacje, utrata historii lub zmiana licznika mogą unieważnić próbę.

Skrypt liczy przyrost opóźnionych klatek w `gfxinfo` oraz medianę odstępu od pierwszej do ostatniej prezentacji klatki w sześciu seriach. Wykorzystuje [actualPresentTime z Androida 12](https://android.googlesource.com/platform/frameworks/native/+/refs/tags/android-12.0.0_r1/services/surfaceflinger/FrameTracker.cpp) dla warstwy launchera. Przerwa powyżej 150 ms rozdziela serie. To przybliżony czas animacji, bez czasu od naciśnięcia przycisku do pierwszej klatki. Testy lokalne uruchomisz przez `python3 -B -m unittest -v test_measure_home`.

### Odczyt ręczny dla dłuższej próby

Zacznij w ustawieniach. Po pierwszym odczycie naciśnij Home, przewijaj te same rzędy przez 20 sekund i powtórz odczyt. Przy kolejnych próbach zachowaj tę samą kolejność i zmieniaj tylko jedno ustawienie naraz.

```sh
adb -s "$TV" shell 'dumpsys gfxinfo com.gathin.tvhome.philips | grep -E "Stats since|Total frames rendered|^Janky frames:"'
```

Jeśli wartość Stats since jest taka sama, podziel przyrost Janky frames przez przyrost Total frames rendered. Gdy licznik się wyzerował lub nie przybyło klatek, powtórz pomiar. Procent w nawiasie obejmuje całą historię licznika. Pomiar nie obejmuje obrazu z HDMI ani odtwarzania filmu.

## Skrócenie animacji na tym egzemplarzu

Wszystkie trzy skale ustawiono na 0,5×. Pierwotnie skale okien i przejść wynosiły 1,0×, a klucz animator_duration_scale nie istniał. Poniższe polecenia przywracają stan sprzed tej zmiany na tym TV. Jeśli od tego czasu ktoś zmienił ustawienia, sprawdź je przed przywróceniem.

```sh
adb -s "$TV" shell 'settings put global window_animation_scale 1.0 && settings put global transition_animation_scale 1.0 && settings delete global animator_duration_scale'
```

Weryfikacja po przywróceniu powinna zwrócić kolejno 1.0, 1.0 i null.

```sh
adb -s "$TV" shell 'for k in window_animation_scale transition_animation_scale animator_duration_scale; do echo "$k=$(settings get global $k)"; done'
```

### Wyniki z 23 grudnia 2026

W teście porównawczym zmieniała się tylko skala animatora. Skale okien i przejść pozostały na 0,5×. Każda próba obejmowała trzy pary ruchów prawo/lewo przez ADB w odstępach około 650 ms. Kolejność prób wynosiła 1×, 0,5×, 0,5×, 1×.

| Skala animatora | Mediana prezentacji 12 animacji | Opóźnione klatki |
| --- | ---: | ---: |
| 1× | 360 ms | 64/186 (34,4%) |
| 0,5× | 300 ms | 47/155 (30,3%) |

Wcześniejszy odczyt 299 i 233 ms dotyczył planowanych chwil synchronizacji (`IntendedVsync`). W tabeli użyto czasów prezentacji z SurfaceFlinger. Wyniki dotyczą wyłącznie badanej nawigacji.

## Podglądy i Alexa

Obie opcje podglądu były włączone. Wyłączono je i sprawdzono stan po ponownym wejściu w menu. Aby je przywrócić, najpierw [włącz launcher Google](cleanyourtv/README.md). Otwórz **Ekran główny** w ustawieniach Android TV i zaznacz **Włącz podgląd obrazu** oraz **Włącz podgląd dźwięku**. Menu Google można otworzyć też przez ADB.

```sh
adb -s "$TV" shell am start -a com.google.android.tvlauncher.SETTINGS -p com.google.android.tvlauncher
```

Wyłączono pakiet Alexy `org.droidtv.amazonalexa` dla użytkownika 0, bez usuwania danych. Przed zmianą zajmował ok. 8 MiB PSS. Po zmianie proces i obie usługi przestały działać. Poniższe polecenie **przywraca pierwotny stan domyślny** pakietu. Drugi odczyt powinien pokazać `enabled=0` zamiast `enabled=3`.

```sh
adb -s "$TV" shell pm default-state --user 0 org.droidtv.amazonalexa
adb -s "$TV" shell 'dumpsys package org.droidtv.amazonalexa | grep "User 0: ceData"'
```

Przy wszystkich skalach 0,5× nawigacja przed tymi zmianami dała 45/155 opóźnionych klatek, po wyłączeniu podglądów 47/156, a po dodatkowym wyłączeniu Alexy 52/157. Te krótkie próby nie wykazały poprawy płynności po ograniczeniu usług. Nie mierzą odtwarzania podglądów po dłuższym zatrzymaniu na kafelku.

## Funkcje do zachowania przy optymalizacji

Domownicy codziennie korzystają z telewizji naziemnej. Zachowaj tuner MediaTek, kanały i przewodnik Philipsa oraz Ambilight i obsługę HDMI. Nie czyść danych org.droidtv.channels. Poniższe aplikacje mają pozostać dostępne wraz z danymi logowania.

| Aplikacja | Pakiet |
| --- | --- |
| Netflix | com.netflix.ninja |
| YouTube | com.google.android.youtube.tv |
| Disney+ | com.disney.disneyplus |
| Max | com.wbd.stream |
| Canal+ | com.canal.android.canal |
| Player | pl.tvn.player.tv |
| TVP VOD | com.tvp.vodtv.tv |
| Prime Video | com.amazon.amazonvideo.livingroom |
| Apple TV | com.apple.atve.androidtv.appletv |
| Eleven Sports | com.elevensportsnetwork.elevenpoland |

Chromecast (`com.google.android.apps.mediashell`) ma pozostać włączony. Pakiet com.google.android.katniss udostępnia też wyszukiwanie systemowe. Pakiet com.google.android.tts odpowiada za syntezę mowy. Rozmiary z dumpsys diskstats dotyczą pamięci masowej i nie określają zużycia RAM.

## HDMI ARC

### Jeśli Samsung HW-N950 milczy po włączeniu TV

1. Zostaw kabel w HDMI 1. Przy włączonym sprawdzaniu w Soundbar ARC odczekaj około minuty na tym samym programie, a po pełnym restarcie Androida około trzech minut. Sprawdź, czy Samsung się włączył. Przerwij próby, gdy zacznie grać.
2. Jeśli pozostał w czuwaniu, włącz go jego pilotem. Jeśli jest na innym wejściu, przyciskiem **Źródło** wybierz **D.IN**. Sprawdź, czy pojawi się **TV ARC**. [Wskazówki Samsunga](https://www.samsung.com/pl/support/tv-audio-video/brak-dzwieku-z-glosnika-samsung-soundbar/)
3. Gdy gra TV, sprawdź **Ustawienia → Dźwięk → Zaawansowane → Wyjście audio → System dźwięku HDMI**. Jeśli trzeba, wybierz na chwilę **Głośniki TV** i wróć do systemu HDMI.
4. Jeśli działa sterowanie Samsungiem, ale nadal nie słychać programu, wejdź w **Ustawienia → Dźwięk → Zaawansowane → Format wyjścia cyfrowego**. Zapamiętaj bieżące ustawienie. Wybierz na chwilę **Stereo (nieskompresowany)**, sprawdź dźwięk, przywróć poprzednią opcję i sprawdź ponownie. Na badanym TV była to opcja **Wielokanałowy (obejście)**. Stereo ogranicza wyjście do dwóch kanałów. [Instrukcja Philipsa, s. 53–54](https://www.documents.philips.com/assets/20230302/21da27669a184baa8980afb900cff5da.pdf#page=53)

### Odczyt i jednorazowa próba z komputera

Przed zmianą ustawień i przed przepięciem kabla włącz telewizję naziemną. Po połączeniu przez ADB wykonaj odczyt w Pythonie 3.9 lub nowszym. Skrypt nie zapisuje logów.

```sh
python3 -B arc.py "$TV"
```

Jeśli wynik to **Tuner → głośniki TV**, a chcesz wrócić do Samsunga, poniższy wariant może włączyć soundbar i przełączyć dźwięk. Sprawdź wcześniej, czy głośność na soundbarze jest odpowiednia.

```sh
python3 -B arc.py "$TV" --restore
```

Opcja `--restore` wysyła co najwyżej jedno `cmd hdmi_control setsam on`. Wymaga włączonego Philipsa z badaną wersją oprogramowania, wykrytego Samsunga na HDMI 1, aktywnych EasyLink i ARC, wyłączonego trybu systemu audio, zgodnych wskazań głośników i braku wyciszenia. Przy innej konfiguracji, w aplikacji bez aktywnego tunera lub przy niepełnym odczycie nie podejmuje próby. Nie ustawia głośności ani formatu. Nie działa w tle.

Po wysłaniu polecenia skrypt ponownie sprawdza trasę nawet przy przekroczeniu czasu odpowiedzi. Kod 0 oznacza, że TV zgłasza trasę z tunera do ARC. Konieczny jest odsłuch. Kod 1 oznacza, że nie udało się potwierdzić tej trasy. Gdy TV już wskazuje ARC i jest cisza, przejdź do próby stereo. Na żywo sprawdzono odczyt oraz ręcznie wysłane polecenie. Działanie warunków skryptu i ponowne odczyty po poleceniu przetestowano lokalnie z symulowanymi odpowiedziami ADB. Testy obu skryptów uruchamia `python3 -B -m unittest -v`.

### Historia CEC i próba po wybudzeniu

Wykonaj odczyt przy działającym dźwięku oraz podczas awarii. Zanotuj godzinę, źródło, stan soundbara i reakcję na regulację głośności.

```sh
adb -s "$TV" shell 'dumpsys hdmi_control | grep -E "mArcEstablished|mSystemAudioActivated|mSystemAudioMute|logical_address: 0x05|hotplug port=|ARC Initi|Initiate ARC|ARC Term|Terminate ARC|Set System Audio Mode"'
```

Adres 0x05 oznacza system audio. Sprawdź port i ostatnie zdarzenia z godziną awarii. Oba pola mArcEstablished i mSystemAudioActivated ustawione na true potwierdzają stan połączenia według TV. Dźwięk sprawdź odsłuchem.

1. Sprawdź odsłuchem dźwięk z aplikacji TV. Wyłącz TV pilotem na minutę, zostawiając HDMI podłączone.
2. Włącz TV tym samym pilotem. Wróć do tego samego materiału. Sprawdź dźwięk i reakcję wyświetlacza soundbara na pojedynczą zmianę głośności.
3. Przed zmianą wyjścia audio wykonaj odczyt powyżej i sprawdź ostatnie zdarzenia poniżej. Jeśli ADB straciło połączenie, ponów `adb connect "$TV"`.

```sh
adb -s "$TV" shell 'dumpsys hdmi_control | grep -E "Standby|Power Status|System Audio|Audio Status|User Control| ARC|Feature Abort|hotplug port=" | tail -50'
```

W historii TV oznacza wysłane komunikaty przez [S], odebrane przez [R]. Sprawdź, czy po zmianie głośności pojawia się odpowiedź Report Audio Status. Sam zapis Power Status może pochodzić z wcześniejszego wybudzenia. Porównuj znaczniki czasu.

### Wynik próby z 23 grudnia 2026

Po krótkim uśpieniu i wybudzeniu dźwięk i regulacja głośności działały. TV potwierdził ARC około 8 sekund po wykryciu portu. Ostatnie potwierdzenie przyszło po około 11 sekundach. Awarię zaobserwowano później, podczas pracy TV.

| Godzina na TV | Obserwacja |
| --- | --- |
| 11:38:53 | TV odebrał z adresu 5 komunikat `Set System Audio Mode 5F:72:00`. Tryb systemu audio wyłączył się mimo zestawionego ARC. Zdarzenie poprzedziło instalację CleanYourTV i czyszczenie cache. |
| 11:50:39 | Tuner rozpoznał polską ścieżkę 48 kHz. Odnotowano odtwarzanie przez głośniki TV. |
| 11:51:45–50 | Jedno `setsam on` zwróciło błąd przekroczenia czasu. Samsung odpowiedział `5F:72:01`, włączył się i przyjmował regulację głośności. TV zgłosił trasę tunera do ARC. W pierwszym odsłuchu nadal brakowało dźwięku. |
| 11:56:08 | Sterownik potwierdził `STEREO`. Użytkownik potwierdził dźwięk z Samsunga. |
| 11:57:29 | Przywrócono `DDP_PASS_THROUGH`. Po wyjściu z ustawień Samsung nadal grał na tym samym kanale. |

Przewód pozostał podłączony. Test potwierdził powrót dźwięku w obu trybach. Nie ustalono, w którym momencie wrócił sygnał ani dlaczego urządzenie audio wyłączyło tryb systemowy. Ustawienie wyjścia nie identyfikuje kodeka bieżącej audycji. Odczyt `mute=1` przy źródle `tv tuner` w warstwie MediaTek występował także przy działającym dźwięku. Próba nie obejmowała wybudzenia po całej nocy. [Kody HDMI-CEC](https://www.kernel.org/doc/html/v4.13/media/uapi/cec/cec-header.html) · [Wsparcie HW-N950/EN](https://www.samsung.com/pl/support/model/HW-N950/EN/)

## Zakończenie sesji

Po zakończeniu rozłącz sesję i wyłącz debugowanie USB w opcjach programisty telewizora.

```sh
adb disconnect "$TV"
```
