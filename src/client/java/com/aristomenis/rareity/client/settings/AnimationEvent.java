package com.aristomenis.rareity.client.settings;

public enum AnimationEvent {
    FISHING("Fishing Festival", 3.60),
    CORPSE("Vanguard Corpses", 2.35),
    SCATHA("Scatha", 3.20),
    GHOST("Ghosts", 3.30),
    REVENANT("Revenant", 3.00),
    TARANTULA("Tarantula", 3.00);

    public final String label;
    final double defaultHold;

    AnimationEvent(String label, double defaultHold) {
        this.label = label;
        this.defaultHold = defaultHold;
    }

    public boolean fullScreen() {
        return this == REVENANT || this == TARANTULA;
    }
}
