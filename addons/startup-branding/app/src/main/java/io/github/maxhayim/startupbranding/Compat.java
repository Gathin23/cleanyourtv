package io.github.maxhayim.startupbranding;

import java.util.ArrayList;
import java.util.List;

/**
 * What can and can't be done about the TV's startup look, from facts about this TV. Plain Java, so the answers
 * are tested on the computer; {@link DeviceInfo} gathers the facts.
 */
final class Compat {
    enum Status {
        WORKS(R.string.status_works, R.string.status_works_heading),
        DEPENDS(R.string.status_depends, R.string.status_depends_heading),
        LAUNCHER(R.string.status_launcher, R.string.status_launcher_heading),
        SYSTEM(R.string.status_system, R.string.status_system_heading),
        NO(R.string.status_no, R.string.status_no_heading);

        /** String resources. */
        final int label, heading;

        Status(int label, int heading) {
            this.label = label;
            this.heading = heading;
        }
    }

    static final class Item {
        /** String resources; {@code detail} may take {@code arg}. */
        final int name, detail;
        final Status status;
        final String arg;

        Item(int name, Status status, int detail) {
            this(name, status, detail, "");
        }

        Item(int name, Status status, int detail, String arg) {
            this.name = name;
            this.status = status;
            this.detail = detail;
            this.arg = arg;
        }
    }

    /** Facts about this TV. */
    static final class Facts {
        int sdk;
        boolean picker, nameSettings, bootAnimationFound;
    }

    private Compat() {
    }

    static List<Item> items(Facts f) {
        List<Item> out = new ArrayList<>();
        out.add(new Item(R.string.compat_welcome, Status.WORKS, R.string.compat_welcome_detail));
        out.add(new Item(R.string.compat_computer, Status.WORKS, R.string.compat_computer_detail));
        out.add(new Item(R.string.compat_picker, f.picker ? Status.WORKS : Status.DEPENDS,
                f.picker ? R.string.compat_picker_yes : R.string.compat_picker_no));
        out.add(new Item(R.string.compat_boot_open, Status.LAUNCHER, f.sdk >= 29
                ? R.string.compat_boot_open_blocked : R.string.compat_boot_open_detail, release(f.sdk)));
        out.add(new Item(R.string.compat_button, Status.LAUNCHER, R.string.compat_button_detail));
        out.add(new Item(R.string.compat_rename, f.nameSettings ? Status.WORKS : Status.SYSTEM,
                f.nameSettings ? R.string.compat_rename_yes : R.string.compat_rename_no));
        out.add(new Item(R.string.compat_animation, Status.SYSTEM,
                f.bootAnimationFound ? R.string.compat_animation_found : R.string.compat_animation_detail));
        out.add(new Item(R.string.compat_logo, Status.NO, R.string.compat_logo_detail));
        // Grouped by status, in the order above within each group.
        out.sort((a, b) -> a.status.ordinal() - b.status.ordinal());
        return out;
    }

    static String release(int sdk) {
        switch (sdk) {
            case 26: return "8.0";
            case 27: return "8.1";
            case 28: return "9";
            case 29: return "10";
            case 30: return "11";
            case 31: return "12";
            case 32: return "12L";
            case 33: return "13";
            case 34: return "14";
            case 35: return "15";
            case 36: return "16";
            default: return "API " + sdk;
        }
    }
}
