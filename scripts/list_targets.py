#!/usr/bin/env python3
"""Read target IDs from the canonical Additional Pipes registry."""
import argparse
from materialize_sources import config

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--generation', choices=['old', '1.21.X', '26.X'])
    parser.add_argument('--bcce-version')
    args = parser.parse_args()
    settings = config()
    for target in settings['targets'].split(','):
        prefix = f'target.{target}.'
        if args.generation and settings[prefix+'build.generation'] != args.generation:
            continue
        if args.bcce_version and settings[prefix+'bcce.version'] != args.bcce_version:
            continue
        print(target)
