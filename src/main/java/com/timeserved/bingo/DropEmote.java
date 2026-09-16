package com.timeserved.bingo;

import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.SpotanimID;

/**
 * The celebration animation played on a successful bingo drop - a plain enum renders as a dropdown
 * in RuneLite's own config panel automatically, no extra UI code needed. Replaces the old fixed
 * "Crab dance on bingo drop" boolean toggle: that was one animation, on or off; this is any of a
 * handful, or off.
 *
 * <p>Every ID here is verified against the actual {@code net.runelite.api.gameval.AnimationID}/
 * {@code SpotanimID} constants this project depends on, not guessed - RuneLite's general player
 * emotes live under an {@code EMOTE_} prefix; {@code HUMAN_EMOTE_CRABDANCE} and {@code RABBIT_EMOTE}
 * are named on their own. {@code JIG} plays {@code EMOTE_DANCE_SCOTTISH} - Jagex's internal name for
 * the Jig emote, sitting in the same naming family as the other dance variants.
 *
 * <p>Most of these are the pose alone, same as the real emote - only a handful of real OSRS emotes
 * pair their animation with a separate particle/graphic effect (a "spotanim"), and only those three
 * carry one here: {@code ACHIEVEMENT_DIARY} ({@code SKILLCAPE_DIARY_SPOTANIM}), {@code AIR_GUITAR}
 * ({@code AIR_GUITAR_SPOTANIM}), {@code PARTY} ({@code FX_EMOTE_PARTY01_ACTIVE}, the confetti burst).
 * {@code spotAnimId} is {@code -1} for every entry with no real companion effect to play.
 * Deliberately only non-looping animations: this plays once as a celebration, the same way the
 * crab dance always has, not as a standing loop.
 *
 * <p>Must be {@code public}: {@link BingoConfig} is a public interface, so ConfigManager backs it
 * with a java.lang.reflect.Proxy that lives in the JDK's own com.sun.proxy package, not this one -
 * every other config method returns a plain public JDK type (boolean/String/Color) so this never
 * came up before. A package-private return type crashes that proxy with an IllegalAccessError the
 * instant dropEmote() is actually called, which for this config method is every single bingo drop.
 */
public enum DropEmote
{
	NONE("Off", -1),
	CRAB_DANCE("Crab dance", AnimationID.HUMAN_EMOTE_CRABDANCE),
	DANCE("Dance", AnimationID.EMOTE_DANCE),
	HEADBANG("Headbang", AnimationID.EMOTE_DANCE_HEADBANG),
	JIG("Jig", AnimationID.EMOTE_DANCE_SCOTTISH),
	FLEX("Flex", AnimationID.EMOTE_FLEX),
	AIR_GUITAR("Air guitar", AnimationID.EMOTE_AIR_GUITAR, SpotanimID.AIR_GUITAR_SPOTANIM),
	PARTY("Party", AnimationID.EMOTE_PARTY, SpotanimID.FX_EMOTE_PARTY01_ACTIVE),
	RABBIT_HOP("Rabbit hop", AnimationID.RABBIT_EMOTE),
	ACHIEVEMENT_DIARY("Achievement diary", AnimationID.DIARY_EMOTE_PLAYERANIM, SpotanimID.SKILLCAPE_DIARY_SPOTANIM);

	private final String label;
	private final int animationId;
	private final int spotAnimId;

	DropEmote(String label, int animationId)
	{
		this(label, animationId, -1);
	}

	DropEmote(String label, int animationId, int spotAnimId)
	{
		this.label = label;
		this.animationId = animationId;
		this.spotAnimId = spotAnimId;
	}

	public int getAnimationId()
	{
		return animationId;
	}

	public int getSpotAnimId()
	{
		return spotAnimId;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
