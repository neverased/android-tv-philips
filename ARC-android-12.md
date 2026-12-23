# HDMI ARC po wybudzeniu telewizora z Androidem 12

**Na tym Philipsie aplikacja może poprosić system o ponowne zastosowanie już wybranej preferencji dźwięku.** Bezpośrednie [sterowanie HDMI-CEC][cec] wymaga uprawnień systemowych. Zbudowany [Soundbar ARC](arc-tv/README.md) korzysta z mechanizmu powiadomień o ustawieniach.

Punktem odniesienia jest AOSP `android-12.0.0_r1`. Próby sprzętowe dotyczą [Philipsa 65PUS7304/12 z oprogramowaniem TPM191E_R.211.000.103.000 i Samsunga HW-N950](README.md#hdmi-arc).

## Jak działa prośba o wznowienie

Android 12 udostępnia do odczytu [preferencję sterowania systemem audio][preference]. Gdy nadal ma ona wartość 1, [aplikacja](arc-tv/src/pl/dom/arc/TvAudio.java) może wywołać [ContentResolver.notifyChange][notify] dla identyfikatora tej preferencji. Nie zapisuje innej wartości. [Obserwator usługi HDMI][observer] ponownie odczytuje ustawienie. Gdy system zna odbiornik audio, [implementacja TV][reapply] może rozpocząć negocjowanie trybu dźwięku. To zachowanie konkretnej implementacji Androida, bez gwarancji zgodności z innymi wersjami.

Na tym egzemplarzu `dumpsys content` pokazał aktywnego obserwatora `settings/global/hdmi_system_audio_control_enabled`. W kontrolowanej próbie o 12:10:34 polecenie wyłączające tryb przez ADB zmieniło preferencję na 0. Aplikacja nie wykonała naprawy. Ustawienie przywrócono ręcznie. O 12:11:32 po wyłączeniu samego Samsunga ARC i tryb systemu audio zgasły, a preferencja pozostała włączona. O 12:11:42 wywołano lokalny test aplikacji przez ADB. TV wysłał `05:70:00:00`, a do 12:11:48 potwierdził ARC i trasę mediów. Użytkownik potwierdził dźwięk. Wersja docelowa nie zawiera odbiornika testowego.

## Co można zrobić bez komputera

- [AudioManager.getDevices(GET_DEVICES_OUTPUTS)][outputs] pozwala szukać [TYPE_HDMI_ARC][arc], a [AudioDeviceCallback][events] zgłasza zmiany listy urządzeń. Obecność wyjścia nie potwierdza trasy tunera ani słyszalnego dźwięku. [getRoutedDevice()][route] opisuje trasę konkretnej aktywnej ścieżki aplikacji.
- Pierwszy wybór [Systemu dźwięku HDMI](README.md#hdmi-arc) pozostaje ręczny w [ustawieniach dźwięku][settings]. Aplikacja nie zmieni wyboru głośników na stałe.

## Dlaczego polecenie z ADB działa inaczej

[HdmiControlManager][manager] jest interfejsem systemowym. Przy [odczycie i zmianie trybu][api] oraz [obsłudze poleceń][entry] usługa [sprawdza uprawnienie][check] [HDMI_CEC][permission]. Polecenie [`cmd hdmi_control setsam on`][cmd] wywołuje tę samą metodę [`setSystemAudioMode(true, …)`][call]. [Powłoka Androida][shell] deklaruje wymagane uprawnienie. Uruchomienie `cmd` z aplikacji [nie nadaje jej praw powłoki][sandbox].

- [HDMI_CEC][hdmi] ma poziom `signature|privileged|vendorPrivileged`. Zwykła aplikacja nie uzyska go przez dialog zgody ani jednorazowe [`pm grant`][grant].
- [DUMP][dump] ma poziom `signature|privileged|development`. Flaga [development][grant] dopuszcza osobne nadanie uprawnienia do [odczytu diagnostyki][diagnostics]. W ten sposób usługa udostępnia osobno [mArcEstablished][connection] i [mSystemAudioActivated][mode]. Samo `DUMP` nie uprawnia do zmiany trybu.

## Czy aplikacja zauważy każde wybudzenie

[BOOT_COMPLETED][boot] dotyczy rozruchu systemu. [SCREEN_ON][screen] sygnalizuje powrót do stanu interaktywnego i wymaga rejestracji przez `registerReceiver()`. Po zakończeniu procesu [rejestracja wygasa][receivers]. Nawet odebranie sygnału nie oznacza gotowości HDMI. Podczas [wykrywania urządzeń][discovery] AOSP odrzuca próbę zmiany trybu.

[Usługa pierwszoplanowa][fgs] wymaga powiadomienia i [zwiększa priorytet procesu][process], ale system nadal może go zakończyć. W Androidzie 12 aplikacje z `targetSdk ≥ 31` mają [ograniczenia uruchamiania takich usług z tła][limits]. Wyjątek obejmuje `BOOT_COMPLETED`. Samo `SCREEN_ON` go nie zapewnia.

[preference]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/core/java/android/provider/Settings.java#10933
[notify]: https://developer.android.com/reference/android/content/ContentResolver#notifyChange(android.net.Uri,%20android.database.ContentObserver,%20int)
[observer]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiControlService.java#757
[reapply]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiCecLocalDeviceTv.java#788
[cec]: https://source.android.com/docs/devices/tv/hdmi-cec
[outputs]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/media/java/android/media/AudioManager.java#6560
[arc]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/media/java/android/media/AudioDeviceInfo.java#78
[events]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/media/java/android/media/AudioManager.java#6678
[route]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/media/java/android/media/AudioRouting.java#43
[settings]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/core/java/android/provider/Settings.java#845
[manager]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/core/java/android/hardware/hdmi/HdmiControlManager.java#61
[api]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiControlService.java#1890
[cmd]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiControlShellCommand.java#108
[call]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiControlShellCommand.java#218
[sandbox]: https://source.android.com/docs/security/app-sandbox
[entry]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiControlService.java#2286
[check]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiControlService.java#1622
[permission]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiControlService.java#173
[shell]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/packages/Shell/AndroidManifest.xml#492
[hdmi]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/core/res/AndroidManifest.xml#1683
[grant]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/pm/permission/PermissionManagerService.java#1487
[dump]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/core/res/AndroidManifest.xml#3385
[diagnostics]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/core/java/com/android/internal/util/DumpUtils.java#94
[mode]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiControlService.java#2296
[connection]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiCecLocalDeviceTv.java#1595
[boot]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/core/java/android/content/Intent.java#2451
[screen]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/core/java/android/content/Intent.java#2331
[receivers]: https://developer.android.com/develop/background-work/background-tasks/broadcasts
[fgs]: https://developer.android.com/develop/background-work/services/fgs
[process]: https://developer.android.com/guide/components/activities/process-lifecycle
[limits]: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
[discovery]: https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-12.0.0_r1/services/core/java/com/android/server/hdmi/HdmiCecLocalDeviceTv.java#734
