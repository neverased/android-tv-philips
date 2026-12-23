package pl.dom.arc;

import java.io.IOException;
import java.io.Reader;

/** Classify the TV's reported output. This cannot tell whether there is sound. */
enum Route {
    ARC, SPEAKER, UNKNOWN;

    static String readDump(Reader reader) throws IOException {
        char[] part = new char[4096];
        StringBuilder text = new StringBuilder();
        for (int n; (n = reader.read(part)) != -1;) {
            if (text.length() + n > 512 * 1024) return "";
            text.append(part, 0, n);
        }
        if (text.indexOf("DUMP TIMEOUT") >= 0 || text.indexOf("Permission Denial") >= 0) return "";
        return text.toString();
    }

    static Route read(String hdmi, String audio) {
        String avr = value(hdmi, "CEC: logical_address: 0x05 ");
        if (!value(hdmi, "mDeviceInfo: CEC: logical_address: 0x00 ").contains(" display_name: 65PUS7304/12 ")
                || !avr.startsWith("device_type: 5 ")
                || !avr.contains(" vendor_id: 240 display_name: Soundbar ")
                || !avr.endsWith(" physical_address: 0x1000 port_id: 1")
                || !"0".equals(value(hdmi, "mPowerStatus: "))
                || !value(hdmi, "hdmi_cec_enabled (int): ").startsWith("1 ")
                || !value(hdmi, "mArcFeatureEnabled: ").startsWith("{1=true,")
                || !"true".equals(value(hdmi, "mSystemAudioControlFeatureEnabled: "))
                || !"true".equals(value(hdmi, "mAutoArcWakeup: "))
                || !"false".equals(value(hdmi, "mSystemAudioMute: "))) return UNKNOWN;

        String music = musicBlock(audio);
        String device = value(music, "Devices: ");
        String sam = value(hdmi, "mSystemAudioActivated: ");
        String arc = value(hdmi, "mArcEstablished: ");
        if (!"false".equals(value(music, "Muted: "))
                || !"false".equals(value(music, "Muted Internally: "))
                || !sam.equals(value(hdmi, "mSamStatusOfArc: "))
                || !sam.equals(value(audio, "mHdmiSystemAudioSupported="))
                || !("true".equals(arc) || "false".equals(arc))) return UNKNOWN;

        if ("true".equals(sam) && "true".equals(arc)
                && ("hmdi_arc".equals(device) || "hdmi_arc".equals(device))) {
            return ARC;
        }
        if ("false".equals(sam) && "speaker".equals(device)) return SPEAKER;
        return UNKNOWN;
    }

    private static String musicBlock(String audio) {
        int start = audio.indexOf("- STREAM_MUSIC:\n");
        int end = audio.indexOf("\n- STREAM_", start + 1);
        if (start < 0 || end < 0 || start != audio.lastIndexOf("- STREAM_MUSIC:\n")) return "";
        return audio.substring(start, end);
    }

    private static String value(String block, String key) {
        String found = null;
        for (String line : block.split("\n")) {
            String s = line.trim();
            if (!s.startsWith(key)) continue;
            if (found != null) return "";
            found = s.substring(key.length());
        }
        return found == null ? "" : found;
    }
}
