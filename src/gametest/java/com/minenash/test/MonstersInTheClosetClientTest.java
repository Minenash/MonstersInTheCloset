package com.minenash.test;

import com.minenash.monsters_in_the_closet.MonstersInTheCloset;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.MixinEnvironment;

/**
 * Tries to sleep at night next to a zombie in singleplayer, checks that the zombie is outlined
 * until the highlight runs out, and that sleeping works once the zombie is gone.
 */
public class MonstersInTheClosetClientTest implements FabricClientGameTest {
	private static final BlockPos BED_FOOT = new BlockPos(5, 100, 5);
	private static final AABB AREA = new AABB(0, 99, 0, 11, 105, 11);

	@Override
	public void runTest(ClientGameTestContext context) {
		MixinEnvironment.getCurrentEnvironment().audit();
		ok("every client mixin applies");

		try (TestSingleplayerContext sp = context.worldBuilder().create()) {
			TestServerContext server = sp.getServer();
			server.runCommand("fill 0 99 0 10 99 10 stone");
			server.runCommand("fill 0 100 0 10 104 10 air");
			server.runOnServer(s -> {
				BlockState bed = Blocks.BED.red().defaultBlockState().setValue(AbstractBedBlock.FACING, Direction.SOUTH);
				s.overworld().setBlock(BED_FOOT, bed.setValue(AbstractBedBlock.PART, BedPart.FOOT), 2);
				s.overworld().setBlock(BED_FOOT.south(), bed.setValue(AbstractBedBlock.PART, BedPart.HEAD), 2);
			});
			server.runCommand("time set night");
			server.runCommand("gamemode survival @a");
			server.runCommand("tp @a 5.5 100 3.5");
			server.runCommand("summon zombie 7 100 6 {NoAI:1b,PersistenceRequired:1b}");
			sp.getConnection().waitForChunksRender();
			context.waitTicks(20);

			useBed(context);
			context.waitFor(client -> MonstersInTheCloset.duration > 0, 100);
			check(!server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().isSleeping()), "the player cannot sleep with a zombie nearby");

			boolean selected = context.computeOnClient(client -> MonstersInTheCloset.list.stream().anyMatch(m -> m.getType() == EntityTypes.ZOMBIE));
			check(selected, "the zombie is selected for highlighting");
			boolean outlined = context.computeOnClient(client -> client.level.getEntitiesOfClass(Monster.class, AREA).stream()
				.anyMatch(client::shouldEntityAppearGlowing));
			check(outlined, "the client draws an outline around the zombie");
			boolean effect = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(Monster.class, AREA).stream()
				.anyMatch(m -> m.hasEffect(MobEffects.GLOWING)));
			check(!effect, "singleplayer outlines the zombie on the client only, without a glowing effect");

			context.getInput().lookAt(new BlockPos(7, 101, 6));
			context.takeScreenshot("monsters-in-the-closet-zombie-outline");

			server.runCommand("kill @e[type=zombie]");
			context.waitTicks(70);
			check(context.computeOnClient(client -> MonstersInTheCloset.list.isEmpty()), "the highlight clears after its 3 second duration");

			useBed(context);
			server.waitFor(s -> s.getPlayerList().getPlayers().getFirst().isSleeping(), 100);
			ok("the player can sleep once the zombie is gone");
		}
	}

	private static void useBed(ClientGameTestContext context) {
		context.getInput().lookAt(BED_FOOT);
		context.waitTicks(5);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(10);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			System.out.println("[MonstersInTheClosetTest] FAIL: " + message);
			throw new AssertionError(message);
		}
		ok(message);
	}

	private static void ok(String message) {
		System.out.println("[MonstersInTheClosetTest] ok: " + message);
	}
}
