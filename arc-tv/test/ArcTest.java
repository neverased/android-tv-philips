package pl.dom.arc;

import java.io.StringReader;
import java.io.IOException;

public final class ArcTest {
    // Odczyty skrócone do pól potrzebnych do rozpoznania trasy.
    static final String HDMI = "mPowerStatus: 0\n"
            + "  mSystemAudioActivated: true\n"
            + "  hdmi_cec_enabled (int): 1 (default: 1) [modifiable]\n"
            + "    mDeviceInfo: CEC: logical_address: 0x00 device_type: 0 cec_version: 5 vendor_id: 36926 display_name: 65PUS7304/12 power_status: 0 physical_address: 0x0000 port_id: 0\n"
            + "    mArcEstablished: true\n"
            + "    mArcFeatureEnabled: {1=true, 2=true, 3=true, 4=true}\n"
            + "    mSystemAudioMute: false\n"
            + "    mSystemAudioControlFeatureEnabled: true\n"
            + "    mSamStatusOfArc: true\n"
            + "    mAutoArcWakeup: true\n"
            + "    CEC: logical_address: 0x05 device_type: 5 cec_version: 5 vendor_id: 240 display_name: Soundbar power_status: 2 physical_address: 0x1000 port_id: 1\n";
    static final String AUDIO = "- STREAM_MUSIC:\n   Muted: false\n   Muted Internally: false\n"
            + "   streamVolume:6\n   Devices: hmdi_arc\n- STREAM_ALARM:\n   Devices: speaker\n"
            + "  mHdmiSystemAudioSupported=true\n";
    static final String OFF = HDMI.replace("mSystemAudioActivated: true", "mSystemAudioActivated: false")
            .replace("mSamStatusOfArc: true", "mSamStatusOfArc: false");
    static final String SPEAKER = AUDIO.replace("hmdi_arc", "speaker").replace("Supported=true", "Supported=false");

    static void expect(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) throws IOException {
        expect(Route.ARC, Route.read(HDMI, AUDIO));
        expect(Route.SPEAKER, Route.read(OFF, SPEAKER));
        expect(Route.ARC, Route.read(HDMI, AUDIO.replace("hmdi_arc", "hdmi_arc")));
        for (String invalid : new String[] {
                OFF.replace("vendor_id: 240 ", "vendor_id: 2400 "),
                OFF.replace("0x1000 port_id: 1", "0x2000 port_id: 2"),
                OFF.replace("65PUS7304/12", "55PUS7304/12"),
                OFF.replace("mPowerStatus: 0", "mPowerStatus: 1"),
                OFF.replace("1=true", "1=false"),
                OFF.replace("hdmi_cec_enabled (int): 1", "hdmi_cec_enabled (int): 0"),
                OFF.replace("mSystemAudioControlFeatureEnabled: true", "mSystemAudioControlFeatureEnabled: false"),
                OFF.replace("mAutoArcWakeup: true", "mAutoArcWakeup: false"),
                OFF.replace("mSystemAudioMute: false", "mSystemAudioMute: true"),
                OFF.replace("mSamStatusOfArc: false", "mSamStatusOfArc: true"),
                OFF.replace("mArcEstablished: true", ""),
                OFF + "mSystemAudioActivated: true\n",
                "Permission Denial"
        }) expect(Route.UNKNOWN, Route.read(invalid, SPEAKER));
        for (String invalid : new String[] {
                SPEAKER.replace("Muted: false", "Muted: true"),
                SPEAKER.replace("Muted Internally: false", "Muted Internally: true"),
                SPEAKER.replace("Devices: speaker", "Devices: bt_a2dp"),
                SPEAKER.replace("Devices: speaker", "Devices: speaker, usb_headset"),
                SPEAKER.replace("Supported=false", "Supported=true"),
                SPEAKER.replace("Supported=false", ""),
                "Permission Denial"
        }) expect(Route.UNKNOWN, Route.read(OFF, invalid));
        expect(Route.UNKNOWN, Route.read(OFF, AUDIO));
        expect(Route.SPEAKER, Route.read(OFF.replace("mArcEstablished: true", "mArcEstablished: false"), SPEAKER));
        expect(Route.UNKNOWN, Route.read(HDMI.replace("mArcEstablished: true", "mArcEstablished: false"), AUDIO));
        System.out.println("OK — rozpoznawanie wyjścia audio");
        // Replay the two observed failure modes with the release decision logic.
        // At 11:38 the ARC link stayed up, at 12:11 it went down with the soundbar.
        for (String failure : new String[] { OFF, OFF.replace("mArcEstablished: true", "mArcEstablished: false") }) {
            WakeCheck attempt = new WakeCheck();
            expect(WakeCheck.Action.WAIT, attempt.observe(Route.read(failure, SPEAKER)));
            expect(WakeCheck.Action.REFRESH, attempt.observe(Route.read(failure, SPEAKER)));
            // CEC may report recovery before Android has switched its audio output.
            expect(WakeCheck.Action.WAIT, attempt.observe(Route.read(HDMI, SPEAKER)));
            expect(WakeCheck.Action.RECOVERED, attempt.observe(Route.read(HDMI, AUDIO)));
            expect(WakeCheck.Action.RECOVERED, attempt.observe(Route.read(failure, SPEAKER)));
        }
        System.out.println("OK — powrót z głośników TV przy zachowanym i zerwanym ARC");
        WakeCheck check = new WakeCheck();
        expect(WakeCheck.Action.WAIT, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.KEEP, check.observe(Route.ARC));
        expect(WakeCheck.Action.KEEP, check.observe(Route.SPEAKER));
        System.out.println("OK — jeśli ARC uruchomi się samo, nie zmieniaj ustawień");
        check = new WakeCheck();
        expect(WakeCheck.Action.WAIT, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.WAIT, check.observe(Route.UNKNOWN));
        expect(WakeCheck.Action.WAIT, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.REFRESH, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.WAIT, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.RECOVERED, check.observe(Route.ARC));
        System.out.println("OK — do wznowienia wymagane są dwie zgodne próbki pod rząd");
        check = new WakeCheck();
        for (int i = 0; i < 3; i++) expect(WakeCheck.Action.WAIT, check.observe(Route.UNKNOWN));
        expect(WakeCheck.Action.SKIP, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.SKIP, check.observe(Route.SPEAKER));
        check = new WakeCheck();
        expect(WakeCheck.Action.WAIT, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.REFRESH, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.WAIT, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.UNCONFIRMED, check.observe(Route.SPEAKER));
        expect(WakeCheck.Action.UNCONFIRMED, check.observe(Route.SPEAKER));
        System.out.println("OK — najwyżej jedna próba, bez ciągłego sprawdzania");
        String awake = "  mWakefulness=Awake\n  mLastWakeTime=2161088 (3367286 ms ago)\n";
        expect("1673-2161088", WakeCheck.id(1673, awake));
        expect("", WakeCheck.id(1673, awake.replace("Awake", "Asleep")));
        expect("", WakeCheck.id(1673, "Permission Denial"));
        expect("", WakeCheck.id(1673, awake + awake));
        expect("", WakeCheck.id(-1, awake));
        expect("1674-2161088", WakeCheck.id(1674, awake));
        System.out.println("OK — wybudzenie i restart mają osobne identyfikatory");
        check = new WakeCheck();
        check.observe(Route.SPEAKER);
        expect(false, check.handled());
        // A restart may repeat an unfinished read, never a request.
        check = new WakeCheck();
        check.observe(Route.SPEAKER);
        expect(WakeCheck.Action.REFRESH, check.observe(Route.SPEAKER));
        expect(true, check.handled());
        check = new WakeCheck();
        check.observe(Route.ARC);
        expect(true, check.handled());
        System.out.println("OK — pojedynczy odczyt głośników nie kończy kontroli");
        check = new WakeCheck();
        check.observe(Route.SPEAKER);
        expect(false, check.expired(64_999));
        expect(true, check.expired(65_000));
        expect(WakeCheck.Action.SKIP, check.observe(Route.SPEAKER));
        check = new WakeCheck();
        check.observe(Route.SPEAKER);
        check.observe(Route.SPEAKER);
        expect(true, check.expired(68_000));
        expect(WakeCheck.Action.UNCONFIRMED, check.observe(Route.SPEAKER));
        System.out.println("OK — po 65 sekundach kontrola kończy się bez kolejnych prób");
        String limit = "x".repeat(512 * 1024);
        expect(limit.length(), Route.readDump(new StringReader(limit)).length());
        expect("", Route.readDump(new StringReader(limit + "x")));
        expect("", Route.readDump(new StringReader(AUDIO + "DUMP TIMEOUT")));
        expect("", Route.readDump(new StringReader("Permission Denial")));
        System.out.println("OK — niepełne i zbyt duże raporty są odrzucane");
    }
}
