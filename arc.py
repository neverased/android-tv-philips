"""Sprawdź połączenie tunera Philips 65PUS7304/12 z Samsungiem na HDMI 1."""

import argparse
import re
import subprocess
import time


READ = r"""
getprop ro.product.model
getprop ro.odm.tpvision.product.swver
dumpsys power | grep "mWakefulness="
dumpsys hdmi_control | grep -E "mSystemAudioActivated:|mSamStatusOfArc:|mSystemAudioMute:|mArcEstablished:|logical_address: 0x05 |mDeviceInfo: CEC: logical_address: 0x00 |hdmi_cec_enabled \(int\)|mSystemAudioControlFeatureEnabled:|mArcFeatureEnabled:"
dumpsys audio | sed -n "/^- STREAM_MUSIC:/,/^   Devices:/p; /mHdmiSystemAudioSupported=/p"
dumpsys media.audio_policy | sed -n "/^Audio Patches:/,/^Audio Policy Mix:/p"
"""


def adb(device, command):
    return subprocess.run(
        ["adb", "-s", device, "shell", command],
        capture_output=True,
        text=True,
        timeout=15,
        stdin=subprocess.DEVNULL,
    )


def tuner_output(reading):
    _, header, patches = reading.partition("Audio Patches:\n")
    if not header or not patches.rstrip().endswith("Audio Policy Mix:"):
        return None
    blocks = re.split(r"^ +Patch \d+:.*$|^Audio Policy Mix:$", patches, flags=re.M)
    routes = [block for block in blocks if "AUDIO_DEVICE_IN_TV_TUNER" in block]
    if len(routes) != 1:
        return None
    match = re.fullmatch(
        r"\[src +1\] Device ID \d+ AUDIO_DEVICE_IN_TV_TUNER\n"
        r" +\[sink +1\] Device ID \d+ AUDIO_DEVICE_OUT_(\w+)",
        routes[0].strip(),
    )
    return match[1] if match else None


def inspect_route(device):
    result = adb(device, READ)
    if result.returncode:
        raise ValueError("Sprawdź połączenie ADB z telewizorem.")
    lines = [line.strip() for line in result.stdout.splitlines() if line.strip()]

    def field(key):
        values = [line[len(key) :] for line in lines if line.startswith(key)]
        return values[0] if len(values) == 1 else ""

    if (
        lines[:2] != ["TPM191E", "TPM191E_R.211.000.103.000"]
        or " display_name: 65PUS7304/12 "
        not in field("mDeviceInfo: CEC: logical_address: 0x00 ")
        or field("mWakefulness=") != "Awake"
    ):
        print("Sprawdź model, wersję oprogramowania i stan zasilania TV.")
        return "unknown"
    soundbar = field("CEC: logical_address: 0x05 ")
    if (
        not soundbar.startswith("device_type: 5 ")
        or " vendor_id: 240 display_name: Soundbar " not in soundbar
        or not soundbar.endswith(" physical_address: 0x1000 port_id: 1")
    ):
        print("TV nie potwierdził obecności soundbara Samsung na HDMI 1.")
        return "unknown"
    if (
        field("mSystemAudioControlFeatureEnabled: ") != "true"
        or not field("hdmi_cec_enabled (int): ").startswith("1 ")
        or not field("mArcFeatureEnabled: ").startswith("{1=true,")
        or field("mArcEstablished: ") != "true"
    ):
        print("Brak potwierdzenia konfiguracji CEC i ARC. Sprawdź EasyLink i D.IN.")
        return "unknown"
    if "- STREAM_MUSIC:" not in lines or any(
        field(key) != "false"
        for key in ("Muted: ", "Muted Internally: ", "mSystemAudioMute: ")
    ):
        print("Sprawdź wyciszenie TV i soundbara lub kompletność odczytu.")
        return "unknown"
    sink = tuner_output(result.stdout)
    devices = field("Devices: ")
    flags = {
        field(key)
        for key in (
            "mSystemAudioActivated: ",
            "mSamStatusOfArc: ",
            "mHdmiSystemAudioSupported=",
        )
    }
    if flags == {"true"} and devices in ("hmdi_arc", "hdmi_arc") and sink == "HDMI_ARC":
        print("Tuner → HDMI ARC według TV. Potwierdź dźwięk odsłuchem na Samsungu.")
        return "arc"
    if flags == {"false"} and devices == "speaker" and sink == "SPEAKER":
        print("Tuner → głośniki TV. ARC zestawione, tryb systemu audio wyłączony.")
        return "speaker"
    print("Odczyt nie potwierdza połączenia tunera z ARC.")
    return "unknown"


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    parser.add_argument("device", help="Adres TV z portem widoczny w adb devices")
    parser.add_argument(
        "--restore",
        action="store_true",
        help="Jednorazowo poproś o włączenie systemu audio, gdy tuner gra przez głośniki TV",
    )
    args = parser.parse_args(argv)
    state = inspect_route(args.device)
    if state == "arc":
        return 0
    if state != "speaker" or not args.restore:
        return 1

    print("Wysyłam jedną prośbę o włączenie systemu audio.", flush=True)
    try:
        acknowledged = adb(args.device, "cmd hdmi_control setsam on").returncode == 0
    except subprocess.TimeoutExpired:
        acknowledged = False
    if not acknowledged:
        print("Brak potwierdzenia polecenia. Sprawdzam rzeczywistą trasę na TV.")
    for delay in (5, 6):
        time.sleep(delay)
        if inspect_route(args.device) == "arc":
            return 0
    print("TV nie potwierdził zmiany trasy. Nie ponawiam polecenia.")
    return 1


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except subprocess.TimeoutExpired:
        raise SystemExit("Brak odpowiedzi ADB. Sprawdź połączenie z TV.") from None
    except (OSError, ValueError) as error:
        raise SystemExit(f"Przerwano sprawdzanie ARC. {error}") from None
