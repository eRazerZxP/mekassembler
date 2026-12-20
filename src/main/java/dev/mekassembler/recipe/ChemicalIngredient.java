package dev.mekassembler.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Chemical ingredient with amount. JSON:
 * <pre>{ "chemical": "mekanism:hydrogen", "amount": 500 }</pre>
 * or
 * <pre>{ "tag": "mekanism:example_tag", "amount": 500 }</pre>
 */
public record ChemicalIngredient(Optional<Holder<Chemical>> chemical, Optional<TagKey<Chemical>> tag, long amount)
        implements Predicate<ChemicalStack> {

    public static final Codec<ChemicalIngredient> CODEC = RecordCodecBuilder.<ChemicalIngredient>create(i -> i.group(
            Chemical.HOLDER_CODEC.optionalFieldOf("chemical").forGetter(ChemicalIngredient::chemical),
            TagKey.codec(MekanismAPI.CHEMICAL_REGISTRY_NAME).optionalFieldOf("tag").forGetter(ChemicalIngredient::tag),
            Codec.LONG.optionalFieldOf("amount", 1000L).forGetter(ChemicalIngredient::amount)
    ).apply(i, ChemicalIngredient::new)).validate(ChemicalIngredient::validate);

    private static final StreamCodec<RegistryFriendlyByteBuf, TagKey<Chemical>> TAG_STREAM_CODEC =
            ResourceLocation.STREAM_CODEC.<RegistryFriendlyByteBuf>cast()
                    .map(rl -> TagKey.create(MekanismAPI.CHEMICAL_REGISTRY_NAME, rl), TagKey::location);

    public static final StreamCodec<RegistryFriendlyByteBuf, ChemicalIngredient> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Chemical.HOLDER_STREAM_CODEC), ChemicalIngredient::chemical,
            ByteBufCodecs.optional(TAG_STREAM_CODEC), ChemicalIngredient::tag,
            ByteBufCodecs.VAR_LONG, ChemicalIngredient::amount,
            ChemicalIngredient::new);

    private static DataResult<ChemicalIngredient> validate(ChemicalIngredient ing) {
        if (ing.chemical.isEmpty() && ing.tag.isEmpty()) {
            return DataResult.error(() -> "Chemical ingredient needs either 'chemical' or 'tag'");
        }
        if (ing.chemical.isPresent() && ing.tag.isPresent()) {
            return DataResult.error(() -> "Chemical ingredient must not define both 'chemical' and 'tag'");
        }
        if (ing.amount <= 0) {
            return DataResult.error(() -> "Chemical ingredient amount must be > 0");
        }
        return DataResult.success(ing);
    }

    @Override
    public boolean test(ChemicalStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (chemical.isPresent()) {
            return stack.is(chemical.get());
        }
        if (tag.isPresent()) {
            TagKey<Chemical> key = tag.get();
            return stack.is(key);
        }
        return false;
    }

    /** All chemicals matching this ingredient (for display/JEI). */
    public List<Chemical> getMatchingChemicals() {
        if (chemical.isPresent()) {
            return List.of(chemical.get().value());
        }
        return tag.flatMap(MekanismAPI.CHEMICAL_REGISTRY::getTag)
                .map(set -> set.stream().map(Holder::value).toList())
                .orElse(List.of());
    }

    public List<ChemicalStack> getDisplayStacks() {
        if (chemical.isPresent()) {
            return List.of(new ChemicalStack(chemical.get(), amount));
        }
        return tag.flatMap(MekanismAPI.CHEMICAL_REGISTRY::getTag)
                .map(set -> set.stream().map(h -> new ChemicalStack(h, amount)).toList())
                .orElse(List.of());
    }

    public Component describe() {
        if (chemical.isPresent()) {
            return chemical.get().value().getTextComponent();
        }
        return Component.literal("#" + tag.map(t -> t.location().toString()).orElse("?"));
    }
}
