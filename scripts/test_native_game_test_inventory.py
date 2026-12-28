"""Pure native evidence stream checks, with no fixture or Forge invocation."""
import itertools
import unittest
import native_game_test_inventory as evidence


class NativeGameTestInventoryTest(unittest.TestCase):
    def test_preserves_all_existing_native_diagnostic_rejections(self):
        evidence.inspect(iter(['[00:00:00] [main/INFO] normal native setup']))
        for invalid in (
            '[00:00:00] [main/ERROR] synthetic guard input', '[00:00:00] [main/FATAL] synthetic guard input',
            'com.electronwill.nightconfig.core.io.ParsingException: Invalid bare key: ["Variant',
            '\tat TRANSFORMER/eanimod@0.11.12/mokiyoki.enhancedanimals.GeneticAnimals.addAnimalsToVillages(GeneticAnimals.java:177)',
            '[00:00:00] [Server thread/WARN] [minecraft/LevelChunk]: Tried to load a block entity for block minecraft:chest but failed at location BlockPos{x=0,y=0,z=0}',
            '[00:00:00] [Server thread/WARN] [net.minecraft.world.level.chunk.LevelChunk/]: Tried to load a DUMMY block entity @ BlockPos{x=0,y=0,z=0} but found not block entity block minecraft:chest',
            '[21Oct2026 09:46:03.457] [main/WARN] [net.minecraftforge.common.loot.LootModifierManager/]: Could not decode GlobalLootModifier id thirst:add_loot_shipwreck_supply',
        ):
            with self.subTest(invalid=invalid), self.assertRaisesRegex(ValueError, 'failed-operation diagnostics'):
                evidence.inspect(iter([invalid]))

    def test_streams_large_log_with_one_exact_population_and_bounded_errors(self):
        success = ['========= 11 GAME TESTS COMPLETE =========\n', 'All 11 required tests passed :)\n']
        evidence.verify(itertools.chain(itertools.repeat('[main/DEBUG] benign noise\n', 200000), success), sorted(evidence.EXPECTED))
        for invalid in [success+success, success[:1], ['10 GAME TESTS COMPLETE\n', success[1]]]:
            with self.assertRaisesRegex(ValueError, 'exact required nursery GameTest population'):
                evidence.verify(iter(invalid), list(evidence.EXPECTED))
        failures = itertools.repeat('[main/ERROR] ' + 'x'*600, 5000)
        with self.assertRaisesRegex(ValueError, r'diagnostics \(5000\)') as raised:
            evidence.inspect(failures)
        self.assertLess(len(str(raised.exception)), 5000)
