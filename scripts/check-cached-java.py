#!/usr/bin/env python3
"""Проверка с явно подготовленным локальным classpath, без разрешения зависимостей Gradle."""
import argparse
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--classpath-file', required=True, type=Path)
args = parser.parse_args()
root = Path(__file__).resolve().parent.parent
jars = args.classpath_file.read_text().strip().split(os.pathsep)
if not jars or any(not Path(p).is_file() or not p.endswith('.jar') for p in jars):
    parser.error('Classpath must contain existing JAR files')
report = root / 'build/reports/cached-java'
report.mkdir(parents=True, exist_ok=True)
(report / 'classpath.sha256').write_text(''.join(
    f'{hashlib.sha256(Path(p).read_bytes()).hexdigest()}  {p}\n' for p in jars))
classpath = os.pathsep.join(jars)
env = os.environ.copy()
# Этот запасной запуск не должен случайно затронуть PostgreSQL или запустить Kafka.
for key in ('NODEWATCH_TEST_DB_URL', 'NODEWATCH_TEST_KAFKA'):
    env.pop(key, None)
with tempfile.TemporaryDirectory(prefix='nodewatch-javac-') as tmp:
    main, test = Path(tmp) / 'main', Path(tmp) / 'test'
    main.mkdir()
    test.mkdir()
    with (report / 'result.log').open('w') as log:
        def run(command):
            subprocess.run(command, cwd=root, env=env, stdout=log,
                           stderr=subprocess.STDOUT, check=True)
        try:
            for source, output, cp in (('src/main/java', main, classpath),
                                       ('src/test/java', test, str(main) + os.pathsep + classpath)):
                sources = sorted(str(p) for p in (root / source).rglob('*.java'))
                run(['javac', '--release', '21', '-parameters', '-encoding', 'UTF-8',
                     '-Xlint:all', '-cp', cp, '-d', str(output), *sources])
            run(['javac', '--release', '21', '-cp', classpath, '-d', str(test),
                 'scripts/CachedJUnitRunner.java'])
            cp = os.pathsep.join((str(test), str(main), 'src/main/resources',
                                  'src/test/resources', classpath))
            run(['java', '-cp', cp, 'ru.nodewatch.domain.DomainChecks'])
            run(['java', '-cp', cp, 'CachedJUnitRunner'])
        except subprocess.CalledProcessError as error:
            print(f'FAILED: exit {error.returncode}; see {report / "result.log"}')
            raise SystemExit(error.returncode)
print(f'PASS (explicit cache classpath, DB/Kafka disabled); report: {report}')
