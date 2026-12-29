package com.timeserved.bingo;

import com.google.gson.Gson;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.runelite.api.NPC;
import net.runelite.client.events.NpcLootReceived;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.http.api.loottracker.LootRecordType;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/**
 * Sends real loot events through the plugin and looks at which tiles it goes
 * on to submit, for tiles that only count drops from certain bosses.
 */
public class LootSourceTest
{
	private static final int GOLD_RING = 1635;
	private static final int VESTIGE = 28279;
	private static final int ONYX = 6571;

	/** As the site sends it: "dt2" and "zulrah" are limited, "ring" is not. */
	private static final String TILES = "["
		+ "{tileId:'dt2',status:'none',itemIds:[28279],allItemIds:[1635,28279],checkSourceIds:[1635],"
		+ "onlyFrom:['Duke Sucellus','The Leviathan','The Whisperer','Vardorvis']},"
		+ "{tileId:'zulrah',status:'none',itemIds:[],allItemIds:[6571],checkSourceIds:[6571],onlyFrom:['Zulrah']},"
		+ "{tileId:'anywhere',status:'none',itemIds:[28319]}"
		+ "]";

	private BingoPlugin plugin;
	private Map<Integer, List<BoardResponse.Tile>> watched;
	private Map<String, Long> attempts;
	private Map<Integer, Integer> beamed;
	private int screenshots;

	private final ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1)
	{
		@Override
		public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit)
		{
			screenshots++;
			return null;
		}
	};

	@Before
	public void setUp() throws Exception
	{
		plugin = new BingoPlugin();
		set("executor", executor);
		set("config", Proxy.newProxyInstance(
			BingoConfig.class.getClassLoader(), new Class<?>[]{BingoConfig.class}, (proxy, method, args) -> {
				switch (method.getName())
				{
					case "apiKey":
						return "key";
					case "dropEmote":
						return DropEmote.NONE;
					case "highlightGroundItems":
						return false;
					default:
						return MethodHandles.privateLookupIn(BingoConfig.class, MethodHandles.lookup())
							.unreflectSpecial(method, BingoConfig.class).bindTo(proxy).invokeWithArguments();
				}
			}));
		watched = get("tilesByItemId");
		attempts = get("recentAttempts");
		beamed = get("recentlyLootedItemTicks");
		watch(TILES);
	}

	@After
	public void tearDown()
	{
		executor.shutdownNow();
	}

	@Test
	public void goldRingCountsFromTheFourBossesOnly()
	{
		for (String boss : new String[]{"Duke Sucellus", "The Leviathan", "The Whisperer", "Vardorvis"})
		{
			assertEquals(boss, Set.of("dt2"), npcDrop(boss, GOLD_RING));
		}
		assertEquals(Set.of(), npcDrop("Crawling Hand", GOLD_RING));
		assertEquals(Set.of(), npcDrop(null, GOLD_RING));
	}

	@Test
	public void wrongBossGetsNoScreenshotAndNoBeam()
	{
		npcDrop("Crawling Hand", GOLD_RING);
		assertEquals(0, screenshots);
		assertFalse(beamed.containsKey(GOLD_RING));
	}

	@Test
	public void onyxCountsFromZulrahOnly()
	{
		assertEquals(Set.of("zulrah"), npcDrop("Zulrah", ONYX));
		assertEquals(Set.of(), chestLoot(LootRecordType.EVENT, "Chambers of Xeric", ONYX));
	}

	@Test
	public void namesMatchDespiteColourTagsAndSpaces()
	{
		assertEquals(Set.of("dt2"), npcDrop("<col=ff9040>Duke\u00a0Sucellus</col>", GOLD_RING));
	}

	@Test
	public void playerNamedLikeABossDoesNotCount()
	{
		assertEquals(Set.of(), chestLoot(LootRecordType.PLAYER, "Zulrah", ONYX));
	}

	@Test
	public void otherItemsDoNotDependOnTheName()
	{
		assertEquals(Set.of("dt2"), npcDrop("Some renamed boss", VESTIGE));
		assertEquals(Set.of("anywhere"), npcDrop("Goblin", 28319));
	}

	@Test
	public void wrongDropDoesNotBlockTheRightOneRightAfterIt()
	{
		plugin.onNpcLootReceived(new NpcLootReceived(npc("Crawling Hand"), stack(GOLD_RING)));
		plugin.onNpcLootReceived(new NpcLootReceived(npc("Vardorvis"), stack(GOLD_RING)));
		// RuneLite reports most kills twice; still one submission.
		plugin.onLootReceived(new LootReceived("Vardorvis", 0, LootRecordType.NPC, stack(GOLD_RING), 1, null));
		assertEquals(Set.of("dt2"), attempts.keySet());
		assertEquals(1, screenshots);
	}

	@Test
	public void boardFromASiteWithoutTheseFieldsWorksAsBefore()
	{
		watch("[{tileId:'old',status:'none',itemIds:[1635]}]");
		assertEquals(Set.of("old"), npcDrop("Crawling Hand", GOLD_RING));
	}

	private Set<String> npcDrop(String npcName, int itemId)
	{
		attempts.clear();
		plugin.onNpcLootReceived(new NpcLootReceived(npc(npcName), stack(itemId)));
		return new TreeSet<>(attempts.keySet());
	}

	private Set<String> chestLoot(LootRecordType type, String name, int itemId)
	{
		attempts.clear();
		plugin.onLootReceived(new LootReceived(name, 0, type, stack(itemId), 1, null));
		return new TreeSet<>(attempts.keySet());
	}

	private void watch(String tiles)
	{
		watched.clear();
		for (BoardResponse.Tile tile : new Gson().fromJson(tiles, BoardResponse.Tile[].class))
		{
			for (int itemId : tile.getItemIds())
			{
				watched.computeIfAbsent(itemId, id -> new ArrayList<>()).add(tile);
			}
		}
	}

	private static List<ItemStack> stack(int itemId)
	{
		return List.of(new ItemStack(itemId, 1));
	}

	private static NPC npc(String name)
	{
		return (NPC) Proxy.newProxyInstance(NPC.class.getClassLoader(), new Class<?>[]{NPC.class},
			(proxy, method, args) -> "getName".equals(method.getName()) ? name : null);
	}

	private void set(String field, Object value) throws Exception
	{
		field(field).set(plugin, value);
	}

	@SuppressWarnings("unchecked")
	private <T> T get(String field) throws Exception
	{
		return (T) field(field).get(plugin);
	}

	private static Field field(String name) throws Exception
	{
		Field field = BingoPlugin.class.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}
}
