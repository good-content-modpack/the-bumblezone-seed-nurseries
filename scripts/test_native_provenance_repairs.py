"""Targeted pure archive/metadata/receipt controls; no fixture preparation or native launch."""
import io
import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import warnings
from zipfile import ZipFile

import native_game_test_inventory as inventory
from native_provider_policy import require_provider

SCRIPTS = Path(__file__).resolve().parent


def load(name):
    spec = importlib.util.spec_from_file_location(name,SCRIPTS/(name+'.py'))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class NativeProvenanceRepairTest(unittest.TestCase):
    def test_provider_metadata_not_dependency_and_normal_alternate_syntax(self):
        require_provider(b"[[mods]]\nmodId = 'fixture'\n", 'fixture')
        require_provider(b'mods = [{ modId = "fixture" }]\n', 'fixture')
        with self.assertRaisesRegex(ValueError,'provided mod'):
            require_provider(b'[[mods]]\nmodId = "peer"\n[[dependencies.peer]]\nmodId = "fixture"\n','fixture')

    def test_exact_test_inventory_and_terminal_counts_reject_replayed_runs(self):
        ids = sorted(inventory.EXPECTED)
        good = '11 GAME TESTS COMPLETE\nAll 11 required tests passed\n'
        inventory.verify(good,ids)
        for log,names in ((good+good,ids),(good.replace('11','111'),ids),(good,ids[:-1]+[ids[0]]),
                          (good,ids[:-1]+['substituted_same_count'])):
            with self.assertRaises(ValueError): inventory.verify(log,names)

    def test_optimized_integrity_scripts_refuse_execution(self):
        for script,args in (('check-flower-contract.py',[]),('prepare-native-canonical-data.py',['--verify','absent'])):
            result = subprocess.run([sys.executable,'-O',str(SCRIPTS/script),*args],capture_output=True,text=True,timeout=10)
            self.assertNotEqual(result.returncode,0)
            self.assertIn('require Python assertions',result.stderr)

    def test_duplicate_sdk_archive_without_index_is_not_a_distinct_origin(self):
        model = load('fixed_native_glm_policy')
        data = json.loads(model.POLICY.read_bytes())
        model.validate_model(data)
        indices = [i for i,p in enumerate(data['selected_sdk_parent_hashes']) if p['index_sha256'] is None]
        self.assertGreaterEqual(len(indices),2)
        data['selected_sdk_parent_hashes'][indices[1]] = data['selected_sdk_parent_hashes'][indices[0]]
        with self.assertRaisesRegex(ValueError,'Fixed53'): model.validate_model(data)

    def test_reverification_requires_every_input_record_and_rejects_linked_ancestry(self):
        prepare = load('prepare-native-canonical-data')
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            binding = root/'sdk-bindings.json'
            binding.write_text('{}')
            import canonical_sdk_roles
            with patch.object(canonical_sdk_roles,'validate',return_value={'test':'roles'}):
                roles, paths = prepare.project_sdk_roles(binding.read_bytes(),binding)
                receipt = {'sdk_bindings_path':str(binding),'sdk_role_binding':roles,'sdk_role_inputs':paths}
                prepare.verify_sdk_roles(receipt)
                paths.pop(str(prepare.REPO/'gradle/native-sdk-roles.gradle'))
                with self.assertRaisesRegex(AssertionError,'coverage'): prepare.verify_sdk_roles(receipt)
            redirected = root/'link'
            redirected.symlink_to(root,target_is_directory=True)
            with self.assertRaisesRegex(ValueError,'Symlink'): prepare.checked_file(redirected/'sdk-bindings.json')

    def test_duplicate_shipping_index_and_fixture_only_resources(self):
        canonical = load('check-native-canonical-archive')
        nursery = load('check-nursery-fixture-archive')
        index = 'data/forge/loot_modifiers/global_loot_modifiers.json'
        expected = (canonical.SCOPE.parents[1]/'src/main/resources'/index).read_bytes()
        for payloads in ((expected,b'different'),(b'different',expected)):
            out = io.BytesIO()
            with warnings.catch_warnings(), ZipFile(out,'w') as z:
                warnings.simplefilter('ignore',UserWarning)
                for data in payloads: z.writestr(index,data)
            with self.assertRaisesRegex(ValueError,'Duplicate'): canonical.check(out)
        with tempfile.TemporaryDirectory() as folder:
            parent = Path(folder)
            fixture, shipping = parent/'fixture', parent/'shipping'
            fixture.mkdir(); shipping.mkdir()
            (fixture/'shared.json').write_bytes(b'fixture')
            (fixture/'extra-only.json').write_bytes(b'not shipping')
            (shipping/'shared.json').write_bytes(b'production')
            for name,data in (('shared.json',b'production'),('shared.json',b'fixture'),('extra-only.json',b'not shipping')):
                out=io.BytesIO()
                with ZipFile(out,'w') as z: z.writestr(name,data)
                if data == b'production': nursery.check(out,[fixture],[shipping])
                else:
                    with self.assertRaisesRegex(ValueError,'Nursery fixture'): nursery.check(out,[fixture],[shipping])


if __name__ == '__main__':
    unittest.main()
