import io
import subprocess
import unittest
from contextlib import redirect_stdout
from unittest.mock import patch

from arc import main


# Fragmenty odczytu z Philipsa po przywróceniu systemu audio.
ARC = """TPM191E
TPM191E_R.211.000.103.000
  mWakefulness=Awake
  mSystemAudioActivated: true
  hdmi_cec_enabled (int): 1 (default: 1) [modifiable]
    mDeviceInfo: CEC: logical_address: 0x00 device_type: 0 cec_version: 5 vendor_id: 36926 display_name: 65PUS7304/12 power_status: 0 physical_address: 0x0000 port_id: 0
    mArcEstablished: true
    mArcFeatureEnabled: {1=true, 2=true, 3=true, 4=true}
    mSystemAudioMute: false
    mSystemAudioControlFeatureEnabled: true
    mSamStatusOfArc: true
    CEC: logical_address: 0x05 device_type: 5 cec_version: 5 vendor_id: 240 display_name: Soundbar power_status: 2 physical_address: 0x1000 port_id: 1
- STREAM_MUSIC:
   Muted: false
   Muted Internally: false
   Min: 0
   Max: 60
   streamVolume:7
   Devices: hmdi_arc
  mHdmiSystemAudioSupported=true
Audio Patches:
  Patch 1: owner uid 1041, handle 74, af handle 92
    [src  1] Mix ID 1 I/O handle 13
    [sink 1] Device ID 2 AUDIO_DEVICE_OUT_SPEAKER
  Patch 2: owner uid 1041, handle 106, af handle 124
    [src  1] Device ID 10 AUDIO_DEVICE_IN_TV_TUNER
    [sink 1] Device ID 101 AUDIO_DEVICE_OUT_HDMI_ARC

Audio Policy Mix:
"""
# Stan odtworzony z flag awarii i zarejestrowanej trasy tunera do głośników.
SPEAKER = (
    ARC.replace("mSystemAudioActivated: true", "mSystemAudioActivated: false")
    .replace("mSamStatusOfArc: true", "mSamStatusOfArc: false")
    .replace("mHdmiSystemAudioSupported=true", "mHdmiSystemAudioSupported=false")
    .replace("Devices: hmdi_arc", "Devices: speaker")
    .replace("101 AUDIO_DEVICE_OUT_HDMI_ARC", "2 AUDIO_DEVICE_OUT_SPEAKER")
)


def reply(output, code=0):
    return subprocess.CompletedProcess([], code, stdout=output)


class ArcTest(unittest.TestCase):
    def invoke(self, *replies, args=()):
        output = io.StringIO()
        with (
            patch("subprocess.run", side_effect=replies) as run,
            redirect_stdout(output),
        ):
            code = main(["test-tv", *args])
        calls = [call.args[0] for call in run.call_args_list]
        for command in calls:
            self.assertEqual(command[:4], ["adb", "-s", "test-tv", "shell"])
        return code, output.getvalue(), [command[4] for command in calls]

    def test_tuner_on_arc_requires_listening_even_when_flags_are_green(self):
        code, message, commands = self.invoke(reply(ARC))
        self.assertEqual(code, 0)
        self.assertIn("Tuner → HDMI ARC", message)
        self.assertIn("odsłuch", message)
        self.assertEqual(len(commands), 1)
        self.assertIn("dumpsys media.audio_policy", commands[0])
        self.assertNotIn("cmd hdmi_control", commands[0])

    def test_recognizes_speaker_fallback_but_does_not_change_it_by_default(self):
        code, message, commands = self.invoke(reply(SPEAKER))
        self.assertEqual(code, 1)
        self.assertIn("Tuner → głośniki TV", message)
        self.assertEqual(len(commands), 1)
        self.assertNotIn("cmd hdmi_control", commands[0])

    @patch("time.sleep")
    def test_slow_reply_triggers_verification_not_a_second_request(self, _sleep):
        for timeout in (
            reply("Set System Audio Mode timed out.", 1),
            subprocess.TimeoutExpired("adb", 15),
        ):
            with self.subTest(timeout=type(timeout).__name__):
                code, message, commands = self.invoke(
                    reply(SPEAKER),
                    timeout,
                    reply(SPEAKER),
                    reply(ARC),
                    args=["--restore"],
                )
                self.assertEqual(code, 0)
                self.assertIn("Tuner → HDMI ARC", message)
                self.assertIn("odsłuch", message)
                read = commands[0]
                self.assertEqual(
                    commands, [read, "cmd hdmi_control setsam on", read, read]
                )

    def test_restore_does_nothing_on_active_arc(self):
        for spelling in ("hmdi_arc", "hdmi_arc"):
            code, _, commands = self.invoke(
                reply(ARC.replace("hmdi_arc", spelling)), args=["--restore"]
            )
            self.assertEqual(code, 0)
            self.assertEqual(len(commands), 1)
            self.assertNotIn("cmd hdmi_control", commands[0])

    @patch("time.sleep")
    def test_command_exit_zero_without_route_change_is_not_success(self, _sleep):
        code, message, commands = self.invoke(
            reply(SPEAKER),
            reply(""),
            reply(SPEAKER),
            reply(SPEAKER),
            args=["--restore"],
        )
        self.assertEqual(code, 1)
        self.assertNotIn("Tuner → HDMI ARC", message)
        self.assertEqual(commands.count("cmd hdmi_control setsam on"), 1)

    def test_restore_rejects_conflicting_mute_reports(self):
        code, _, commands = self.invoke(
            reply(SPEAKER.replace("Muted: false", "Muted: false\n   Muted: true")),
            args=["--restore"],
        )
        self.assertEqual(code, 1)
        self.assertEqual(len(commands), 1)

    def test_restore_needs_exactly_one_complete_route_from_the_tuner(self):
        for extra in (
            "    [sink 2] Device ID 17 AUDIO_DEVICE_OUT_BLUETOOTH_A2DP",
            "  Patch 3: owner uid 1041, handle 107, af handle 125\n"
            "    [src  1] Device ID 10 AUDIO_DEVICE_IN_TV_TUNER",
            "    [src  2] Device ID 11 AUDIO_DEVICE_IN_HDMI",
            None,
        ):
            with self.subTest(extra=extra):
                tail = extra + "\n\nAudio Policy Mix:" if extra else ""
                reading = SPEAKER.replace("\nAudio Policy Mix:", tail)
                code, _, commands = self.invoke(reply(reading), args=["--restore"])
                self.assertEqual(code, 1)
                self.assertEqual(len(commands), 1)

    def test_restore_refuses_unrecognized_or_incomplete_state(self):
        for original, changed in (
            ("TPM191E\n", "OTHER\n"),
            ("211.000.103.000", "211.000.102.000"),
            ("65PUS7304/12", "55PUS7304/12"),
            ("Awake", "Asleep"),
            ("vendor_id: 240 ", "vendor_id: 2400 "),
            ("Soundbar", "Receiver"),
            ("0x1000 port_id: 1", "0x2000 port_id: 2"),
            ("hdmi_cec_enabled (int): 1", "hdmi_cec_enabled (int): 0"),
            (
                "mSystemAudioControlFeatureEnabled: true",
                "mSystemAudioControlFeatureEnabled: false",
            ),
            ("1=true", "1=false"),
            ("mArcEstablished: true", "mArcEstablished: false"),
            ("mSystemAudioMute: false", "mSystemAudioMute: true"),
            ("Muted: false", "Muted: true"),
            ("Muted Internally: false", "Muted Internally: true"),
            ("Devices: speaker", "Devices: bt_a2dp"),
            ("mSamStatusOfArc: false", "mSamStatusOfArc: true"),
            ("mSystemAudioActivated: false", "mSamStatusOfArc: false"),
            ("mHdmiSystemAudioSupported=false", ""),
            ("AUDIO_DEVICE_IN_TV_TUNER", "AUDIO_DEVICE_IN_HDMI"),
            ("AUDIO_DEVICE_OUT_SPEAKER", "AUDIO_DEVICE_OUT_HDMI_ARC"),
        ):
            with self.subTest(field=original):
                code, message, commands = self.invoke(
                    reply(SPEAKER.replace(original, changed)), args=["--restore"]
                )
                self.assertEqual(code, 1)
                self.assertNotIn("Tuner → głośniki TV", message)
                self.assertEqual(len(commands), 1)
                self.assertNotIn("cmd hdmi_control", commands[0])
