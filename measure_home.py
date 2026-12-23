"""Porównanie dwóch odczytów gfxinfo i SurfaceFlinger z Philipsa 65PUS7304/12."""

import argparse
import re
import subprocess
from statistics import median


def parse(sample):
    stats = re.search(
        r"Stats since: (\d+)ns\s+Total frames rendered: (\d+)\s+Janky frames: (\d+)",
        sample,
    )
    if not stats:
        raise ValueError("Brak statystyk launchera.")
    since, total, janky = map(int, stats.groups())
    # Druga kolumna FrameTracker.dumpStats to actualPresentTime w ns.
    times = [int(t) for t in re.findall(r"^\d+[ \t]+(\d+)[ \t]+\d+$", sample, re.M)]
    return since, total, janky, times


def measure(before, after):
    start, total, janky, history = parse(before)
    end, new_total, new_janky, times = parse(after)
    frames, late = new_total - total, new_janky - janky
    if start != end or frames <= 0 or not 0 <= late <= frames:
        raise ValueError("Reset licznika, brak nowych klatek lub niespójny odczyt.")
    if not history or len(times) <= frames or times[-frames - 1] != history[-1]:
        raise ValueError("Brak wspólnej historii klatek. Powtórz próbę.")
    moves = []
    previous = history[-1]
    for t in times[-frames:]:
        if not 0 < previous < t < 2**63 - 1:
            raise ValueError("Błędny czas w historii wyświetlania.")
        if t - previous > 150_000_000:
            moves.append([])
        elif not moves:
            raise ValueError("Na początku pomiaru trwała animacja. Powtórz próbę.")
        moves[-1].append(t)
        previous = t
    if len(moves) != 6 or any(len(m) < 2 for m in moves):
        raise ValueError("Potrzeba 6 oddzielnych animacji. Powtórz próbę.")
    duration = median((m[-1] - m[0]) / 1e6 for m in moves)
    return frames, late, duration


def snapshot(device, preview=False, *, clean=False):
    if clean:
        component = "com.gathin.tvhome.philips/com.gathin.tvhome.MainActivity"
        name = "CleanYourTV Home"
    elif preview:
        component = "com.gathin.tvhome.preview/com.gathin.tvhome.MainActivity"
        name = "CleanYourTV"
    else:
        component = (
            "com.google.android.tvlauncher/com.google.android.tvlauncher.MainActivity"
        )
        name = "ekran główny Android TV"
    package = component.split("/")[0]
    command = f"""
        dumpsys window | grep mCurrentFocus | grep -qF '{component}}}' || exit 2
        dumpsys gfxinfo {package} | grep -E 'Stats since|Total frames rendered|^Janky frames:'
        dumpsys SurfaceFlinger --latency '{component}#0'
    """
    result = subprocess.run(
        ["adb", "-s", device, "shell", command],
        capture_output=True,
        text=True,
        timeout=15,
        stdin=subprocess.DEVNULL,
    )
    if result.returncode:
        raise ValueError(f"Sprawdź połączenie ADB i otwórz {name}.")
    return result.stdout


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("device", help="Adres TV z portem widoczny w adb devices")
    screens = parser.add_mutually_exclusive_group()
    screens.add_argument(
        "--preview", action="store_true", help="Pomiar w aplikacji CleanYourTV"
    )
    screens.add_argument(
        "--clean", action="store_true", help="Pomiar na ekranie CleanYourTV Home"
    )
    args = parser.parse_args()
    before = snapshot(args.device, args.preview, clean=args.clean)
    screen = "W CleanYourTV" if args.preview else "Na ekranie głównym Android TV"
    if args.clean:
        screen = "Na ekranie CleanYourTV Home"
    input(
        f"{screen} wykonaj 3 pary prawo/lewo co ok. 0,7 s. "
        "Odczekaj sekundę i naciśnij Enter na komputerze. "
    )
    frames, late, duration = measure(
        before, snapshot(args.device, args.preview, clean=args.clean)
    )
    print(
        f"Mediana czasu animacji {duration:.0f} ms. "
        f"Opóźnione klatki {late}/{frames} ({late / frames:.1%})."
    )


if __name__ == "__main__":
    try:
        main()
    except (OSError, EOFError, subprocess.TimeoutExpired, ValueError) as error:
        raise SystemExit(f"Pomiar przerwany. {error}") from None
