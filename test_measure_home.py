import subprocess
import unittest
from unittest.mock import patch

from measure_home import main, measure


def sample(total, janky, times, since=943344134521):
    rows = "".join(
        f"{t - (i % 4) * 2_000_000}\t{t}\t{t - (i % 4) * 1_000_000}\n"
        for i, t in enumerate(times)
    )
    return (
        f"Stats since: {since}ns\nTotal frames rendered: {total}\n"
        f"Janky frames: {janky} (15.00%)\n16666666\n{rows}"
    )


HISTORY = [1_000_000_000, 1_020_000_000]
MOVES = [
    (2_000 + i * 800 + t) * 1_000_000
    for i, duration in enumerate((60, 120, 80, 100, 140, 190))
    for t in (0, 20, 50, duration)
]
BEFORE = sample(100, 15, HISTORY)


class HomeTest(unittest.TestCase):
    def test_cli_measures_the_screen_named_in_the_prompt(self):
        for flags, name, component in (
            (
                [],
                "Android TV",
                "com.google.android.tvlauncher/com.google.android.tvlauncher.MainActivity",
            ),
            (
                ["--preview"],
                "CleanYourTV",
                "com.gathin.tvhome.preview/com.gathin.tvhome.MainActivity",
            ),
            (
                ["--clean"],
                "CleanYourTV Home",
                "com.gathin.tvhome.philips/com.gathin.tvhome.MainActivity",
            ),
        ):
            with (
                self.subTest(screen=name),
                patch("sys.argv", ["measure_home.py", "tv", *flags]),
                patch("subprocess.run") as run,
                patch("builtins.input") as prompt,
                patch("builtins.print"),
            ):
                run.side_effect = [
                    subprocess.CompletedProcess([], 0, stdout=data)
                    for data in (BEFORE, sample(124, 21, HISTORY + MOVES))
                ]
                main()
                self.assertIn(name, prompt.call_args.args[0])
                self.assertEqual(run.call_count, 2)
                for call in run.call_args_list:
                    command = call.args[0]
                    self.assertEqual(command[:4], ["adb", "-s", "tv", "shell"])
                    self.assertIn(f"gfxinfo {component.split('/')[0]}", command[4])
                    self.assertIn(f"--latency '{component}#0'", command[4])

    def test_only_new_frames_and_presented_time_per_move(self):
        after = sample(124, 21, HISTORY + MOVES)
        self.assertEqual(measure(BEFORE, after), (24, 6, 110))

    def test_rejects_reset_even_if_counters_grew(self):
        with self.assertRaisesRegex(ValueError, "licznik"):
            measure(BEFORE, sample(124, 21, HISTORY + MOVES, since=99))

    def test_requires_six_distinct_moves(self):
        with self.assertRaisesRegex(ValueError, "6"):
            measure(BEFORE, sample(120, 21, HISTORY + MOVES[:-4]))

    def test_incomplete_frame_history(self):
        for data in (
            [],
            MOVES,
            HISTORY + MOVES[:-1],
            HISTORY + MOVES[:-1] + [2**63 - 1],
        ):
            with self.subTest(count=len(data)):
                with self.assertRaisesRegex(ValueError, "historii"):
                    measure(BEFORE, sample(124, 21, data))

    def test_rejects_animation_in_progress_at_start(self):
        started = sample(101, 15, HISTORY + MOVES[:1])
        with self.assertRaisesRegex(ValueError, "trwała"):
            measure(started, sample(124, 21, HISTORY + MOVES))
