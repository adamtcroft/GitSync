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
}
