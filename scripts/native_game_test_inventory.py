"""Checks actual registry names against one complete required native-test summary."""
import argparse
import io
import json
from pathlib import Path
import re

EXPECTED = frozenset({
    'flowersplanttallandpropagatewithoutinstantloops',
    'maturityusesactualkelpandgourdstates',
    'harvestrequiressourcedplantingandrealproduce',
    'flowerrelocationconservesquantity',
    'seedsplaceonepetalunitandnativebonemealcannotmultiplyit',
    'tallhalflootandsnifferdiggingcannotleakofforiginseeds',
    'installedflowertagshaveexplicitclassification',
    'nativewildlootneveryieldspropagules',
    'wilddiscoveryneedsactualrealplayerproduce',
    'edibleandshearedstockcannotuseblockitemplacement',
    'eitherricehalfisconsumedwithonenativedrop',
})


BLOCK_ENTITY = re.compile(r'\[(?:net\.minecraft\.world\.level\.chunk\.LevelChunk|minecraft/LevelChunk)/?\]: (.*)$')
FAILURES = ('/ERROR]', '/FATAL]', '[ERROR]', '[FATAL]', 'Mixin apply failed', 'Could not decode GlobalLootModifier',
            'com.electronwill.nightconfig.core.io.ParsingException:',
            'mokiyoki.enhancedanimals.GeneticAnimals.addAnimalsToVillages(GeneticAnimals.java:')
PASSED = re.compile(r'\bAll (\d+) required tests passed\b')
COMPLETE = re.compile(r'\b(\d+) GAME TESTS COMPLETE\b')


def diagnostic_failure(line):
    match = BLOCK_ENTITY.search(line)
    message = match.group(1) if match else ''
    return ((message.startswith('Tried to load a block entity for block ') and ' but failed at location ' in message)
            or (message.startswith('Tried to load a DUMMY block entity @ ') and ' but found not block entity block ' in message)
            or any(token in line for token in FAILURES))


def inspect(lines, require_population=False):
    examples = []
    count = 0
    results = [0, 0]
    invalid_count = False
    for line in lines:
        if diagnostic_failure(line):
            count += 1
            if len(examples) < 8: examples.append(line.rstrip()[:512])
        if require_population:
            for i, pattern in enumerate((PASSED, COMPLETE)):
                for match in pattern.finditer(line):
                    results[i] += 1
                    invalid_count |= match.group(1).lstrip('0') != str(len(EXPECTED))
    if count:
        raise ValueError(f'Unexpected native failed-operation diagnostics ({count}): {examples}')
    if require_population and (invalid_count or results != [1, 1]):
        raise ValueError('Expected one complete exact required nursery GameTest population')


def verify(log, observed):
    if (not isinstance(observed, list) or len(observed) != len(EXPECTED)
            or any(type(test) is not str for test in observed) or set(observed) != EXPECTED):
        raise ValueError('Actual registered required nursery test identities differ')
    inspect(io.StringIO(log) if isinstance(log, str) else log, require_population=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('log', type=Path)
    parser.add_argument('proof', type=Path)
    parser.add_argument('--console', type=Path)
    parser.add_argument('--debug', type=Path)
    args = parser.parse_args()
    for log in (args.console, args.debug):
        if log is not None:
            if log.stat().st_size == 0: raise ValueError(f'Missing/empty native log: {log}')
            with log.open(encoding='utf-8') as stream:
                inspect(stream)
    with args.log.open(encoding='utf-8') as stream:
        verify(stream, json.loads(args.proof.read_text(encoding='utf-8'))['registeredRequiredTests'])


if __name__ == '__main__':
    main()
