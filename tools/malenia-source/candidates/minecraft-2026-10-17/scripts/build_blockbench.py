"""Create new candidate tabs through local MCP, saving only in this directory."""
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(OUT.parents[1] / 'scripts'))
import blockbench_appearance as bb


class CandidateBlockbench(bb.Blockbench):
    def call(self, tool_name, **args):
        if tool_name == 'create_project':
            args['name'] = args['name'].replace('refined source rig', 'MC candidate 2026-10-17')
        return super().call(tool_name, **args)


if __name__ == '__main__':
    bb.WORK = OUT
    client = CandidateBlockbench('http://localhost:3000/bb-mcp')
    for phase in ['malenia','malenia_phase_two']:
        bb.build(client,phase)
