import 'dart:async';
import 'dart:io';

import 'package:GitSync/planner/planner_repository.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:path/path.dart' as p;

void main() {
  late Directory temp;
  late Directory repo;
  late Directory planner;

  setUp(() async {
    temp = await Directory.systemTemp.createTemp('planner-repository-');
    repo = await Directory(p.join(temp.path, 'Documents')).create();
    await Directory(p.join(repo.path, '.git')).create();
    planner = await Directory(p.join(repo.path, 'Planner')).create();
  });

  tearDown(() async => temp.delete(recursive: true));

  test('finds the configured repository that owns the planner', () async {
    final other = await Directory(p.join(temp.path, 'Other')).create();
    expect(await plannerRepositoryIndex(planner.path, [other.path, repo.path]), 1);
  });

  test('does not send a nested repository to its parent', () async {
    await Directory(p.join(planner.path, '.git')).create();
    expect(await plannerRepositoryIndex(planner.path, [repo.path]), isNull);
    expect(await plannerRepositoryIndex(planner.path, [repo.path, planner.path]), 1);
  });

  test('does not match a similarly named folder or a missing path', () async {
    final other = await Directory(p.join(temp.path, 'Documents-copy')).create();
    expect(await plannerRepositoryIndex(other.path, [repo.path]), isNull);
    expect(await plannerRepositoryIndex(planner.path, ['', '${repo.path}-missing']), isNull);
  });

  test('a save during sync waits for the first request and survives its failure', () async {
    final queue = PlannerSyncQueue();
    final network = Completer<void>();
    final first = queue.enqueue(() => network.future);
    final failure = expectLater(first, throwsStateError);
    var savedAgain = false;
    final second = queue.enqueue(() async {
      savedAgain = true;
    });
    await Future<void>.delayed(Duration.zero);
    expect(savedAgain, isFalse);
    network.completeError(StateError('offline'));
    await failure;
    await second;
    expect(savedAgain, isTrue);
  });

  test('push follows a completed pull even when the remote has no changes', () async {
    for (final changed in [true, false]) {
      final calls = <String>[];
      final result = await pullThenPush(
        hasConflicts: () async => false,
        pull: () async {
          await Future<void>.delayed(Duration.zero);
          calls.add('pull');
          return changed;
        },
        push: (filePaths) async {
          expect(filePaths, ['Planner/2027/January01_2027.ap']);
          calls.add('push');
          return true;
        },
        filePaths: ['Planner/2027/January01_2027.ap'],
      );
      expect(calls, ['pull', 'push']);
      expect(result, 'Sync complete');
    }
  });

  test('a failed pull or a new conflict stops the push', () async {
    for (final failed in [true, false]) {
      var pulled = false;
      final result = await pullThenPush(
        hasConflicts: () async => pulled,
        pull: () async {
          pulled = true;
          return failed ? null : true;
        },
        push: (_) async => fail('unexpected push'),
        filePaths: ['Planner/2027/January01_2027.ap'],
      );
      expect(result, contains(failed ? 'Pull failed' : 'conflicts'));
    }
  });

  test('sync integrates remote files and uploads only the page saved on phone', () async {
    final remote = <String, String>{
      'Planner/2027/YearOf2027.ap': 'new remote plan',
      'Planner/.agents/skills/planner/references/planner_format.md': 'new remote wording',
    };
    final phonePage = 'Planner/2026/12_December/WeekOfDecember28/January01_2027.ap';
    final phone = <String, String>{
      'Planner/2027/YearOf2027.ap': 'old stale plan',
      'Planner/.agents/skills/planner/references/planner_format.md': 'old stale wording',
      phonePage: 'phone checkoffs',
    };
    final pushedPaths = <String>[];
    final calls = <String>[];

    final result = await pullThenPush(
      hasConflicts: () async => false,
      pull: () async {
        calls.add('pull');
        phone.addAll(remote);
        return true;
      },
      push: (filePaths) async {
        calls.add('push');
        pushedPaths.addAll(filePaths);
        for (final filePath in filePaths) {
          remote[filePath] = phone[filePath]!;
        }
        return true;
      },
      filePaths: [phonePage],
    );

    expect(result, 'Sync complete');
    expect(calls, ['pull', 'push']);
    expect(pushedPaths, [phonePage]);
    expect(phone['Planner/2027/YearOf2027.ap'], 'new remote plan');
    expect(remote['Planner/2027/YearOf2027.ap'], 'new remote plan');
    expect(remote['Planner/.agents/skills/planner/references/planner_format.md'], 'new remote wording');
  });
}
