'use strict';

const { execFileSync } = require('node:child_process');
const path = require('node:path');

execFileSync(process.env.PYTHON || 'python', [
    '-B', path.resolve(__dirname, '../blocks/build_blocks.py'), 'putrescent_altar_top', 'putrescent_altar_side'
], { stdio: 'inherit' });
