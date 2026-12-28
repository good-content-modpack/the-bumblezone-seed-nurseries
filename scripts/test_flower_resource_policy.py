#!/usr/bin/env python3
"""Pure input shape tests; no staged mod, pack launch or data generation."""
import hashlib
import importlib.util
from pathlib import Path
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('flower_contract', Path(__file__).with_name('check-flower-contract.py'))
contract = importlib.util.module_from_spec(spec)
spec.loader.exec_module(contract)


class FlowerResourcePolicyTest(unittest.TestCase):
    def test_only_exact_reviewed_source_bytes_can_bypass_json_parse(self):
        path = 'data/example/recipes/item.json'
        approved = b'{"type":"fixture:custom"}documented trailing bytes'
        with patch.object(contract, 'REVIEWED_MALFORMED_RECIPES', {('pinned.jar', path): hashlib.sha256(approved).hexdigest()}):
            self.assertIsNone(contract.decode_recipe('pinned.jar', path, approved))
            for jar, resource, raw in [('other.jar', path, approved), ('pinned.jar', path+'2', approved),
                                       ('pinned.jar', path, approved+b'?'), ('pinned.jar', path, b'\xff')]:
                with self.subTest(jar=jar, resource=resource, raw=raw), self.assertRaisesRegex(ValueError, 'Invalid native JSON recipe'):
                    contract.decode_recipe(jar, resource, raw)
        self.assertEqual(contract.decode_recipe('ordinary.jar', path, b'{"result":"fixture:result"}'),
                         {'result':'fixture:result'})
        with self.assertRaisesRegex(ValueError, 'not an object'):
            contract.decode_recipe('ordinary.jar', path, b'[]')

    def test_infuser_exception_allows_only_the_pinned_one_for_one_shape(self):
        valid = dict(type='goety:cursed_infuser_recipes', ingredient={'item':'minecraft:spore_blossom'},
                     result='goety:corpse_blossom', cookingTime=60)
        self.assertTrue(contract.exact_infuser_exchange(valid))
        for altered in (dict(result={'item':'goety:corpse_blossom','count':2}),
                        dict(result=['goety:corpse_blossom','goety:corpse_blossom']),
                        dict(outputs=['fixture:another']), dict(count=2), dict(cookingTime=False),
                        dict(ingredient={'item':'minecraft:spore_blossom','count':0})):
            self.assertFalse(contract.exact_infuser_exchange(dict(valid, **altered)))
