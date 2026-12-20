package dev.mekassembler.registry;

import mekanism.api.text.ILangEntry;

/**
 * Mekanism-style translation keys (block description, tooltips).
 */
public enum AssemblerLang implements ILangEntry {
    DESCRIPTION_BASIC_ASSEMBLER("description.mekassembler.basic_assembler"),
    DESCRIPTION_ADVANCED_ASSEMBLER("description.mekassembler.advanced_assembler"),
    DESCRIPTION_ELITE_ASSEMBLER("description.mekassembler.elite_assembler");

    private final String key;

    AssemblerLang(String key) {
        this.key = key;
    }

    @Override
    public String getTranslationKey() {
        return key;
    }
}
