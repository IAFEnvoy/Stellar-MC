package com.iafenvoy.stellar.data.background;

import java.util.SplittableRandom;

final class StarColors {
    private StarColors() {
    }

    static int sample(SplittableRandom random) {
        return switch (random.nextInt(8)) {
            case 0 -> 0xffc68c;
            case 1, 2 -> 0xabcaff;
            default -> 0xe7edff;
        };
    }
}
