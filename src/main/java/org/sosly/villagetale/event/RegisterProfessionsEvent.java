package org.sosly.villagetale.event;

import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.profession.ProfessionRegistry;

public class RegisterProfessionsEvent {
    private final ProfessionRegistry registry;

    public RegisterProfessionsEvent(ProfessionRegistry professions) {
        this.registry = professions;
    }

    public void register(IProfession profession) {
        registry.register(profession);
    }
}
