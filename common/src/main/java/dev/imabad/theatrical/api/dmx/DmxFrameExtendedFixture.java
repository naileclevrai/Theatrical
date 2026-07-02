package dev.imabad.theatrical.api.dmx;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Optional extension for fixtures whose DMX visual state exceeds the standard light fields
 * (e.g. multi-beam lasers). Entries are appended after the base {@link DmxFrameFlags} payload.
 */
public interface DmxFrameExtendedFixture {

    byte EXTRA_TYPE_LASER = 1;

    byte dmxFrameExtraType();

    void writeDmxFrameExtras(FriendlyByteBuf buf);

    void applyDmxFrameExtras(FriendlyByteBuf buf);
}
