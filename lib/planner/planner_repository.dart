import 'dart:io';

import 'package:GitSync/api/manager/git_manager.dart';
import 'package:GitSync/api/manager/settings_manager.dart';
import 'package:GitSync/api/manager/storage.dart';
import 'package:GitSync/global.dart';
import 'package:GitSync/src/rust/frb_generated.dart';
import 'package:home_widget/home_widget.dart';
import 'package:path/path.dart' as p;

//////////////////////////////////////////////////////////////////////////////
// Planner repository actions
//
// Find the Git repository that owns the planner folder. A nested repository
// must be configured in GitSync itself before we can send changes to it.
//////////////////////////////////////////////////////////////////////////////

Future<int?> plannerRepositoryIndex(String folder, List<String> configuredPaths) async {
  Future<String?> resolve(String path) async {
    if (path.isEmpty) return null;
    try {
      return await Directory(path).resolveSymbolicLinks();
    } on FileSystemException {
      return null;
    }
  }

  var directory = await resolve(folder);
  if (directory == null) return null;
  while (true) {
    final git = p.join(directory!, '.git');
    if (await FileSystemEntity.type(git) != FileSystemEntityType.notFound) break;
    final parent = p.dirname(directory);
    if (parent == directory) return null;
    directory = parent;
  }
  for (var index = 0; index < configuredPaths.length; index++) {
    final candidate = await resolve(configuredPaths[index]);
    if (candidate != null && p.equals(candidate, directory)) return index;
  }
  return null;
}

//////////////////////////////////////////////////////////////////////////////
// Background planner sync
//
// Integrate remote changes before uploading the page named by Android.
// Serialize saves so the newer page waits for the active sync to finish.
//////////////////////////////////////////////////////////////////////////////

class PlannerSyncQueue {
  Future<void> _tail = Future.value();

  Future<void> enqueue(Future<void> Function() action) {
    final next = _tail.then((_) => action());
    _tail = next.catchError((Object _) {});
    return next;
  }
}

final _queue = PlannerSyncQueue();

Future<void> runPlannerRepositoryAction(Uri uri) => _queue.enqueue(() => _sync(uri));

Future<String> pullThenPush({
  required Future<bool> Function() hasConflicts,
  required Future<bool?> Function() pull,
  required Future<bool?> Function(List<String> filePaths) push,
  required List<String> filePaths,
}) async {
  const conflict = 'Resolve conflicts in GitSync before syncing.';
  if (await hasConflicts()) return conflict;
  // A false result also means the remote is up to date. Local edits still need uploading.
  if (await pull() == null) return 'Pull failed. Open GitSync for details.';
  if (await hasConflicts()) return conflict;
  if (await push(filePaths) != true) return 'Push incomplete. Open GitSync for details.';
  return 'Sync complete';
}

Future<void> _sync(Uri uri) async {
  final widget = int.tryParse(uri.queryParameters['widget'] ?? '');
  final request = uri.queryParameters['request'];
  if (widget == null || request == null) return;
  final key = 'planner_sync_request_$widget';
  final resultKey = 'planner_sync_result_$request';
  if (await HomeWidget.getWidgetData<String>(key) != request || await HomeWidget.getWidgetData<String>(resultKey) != null) return;
  var result = 'Sync failed. Open GitSync for details.';
  try {
    if (!RustLib.instance.initialized) await RustLib.init();
    await GitManager.initializeLibgit2();
    final names = await repoManager.getStringList(StorageKey.repoman_repoNames);
    final paths = <String>[];
    for (var index = 0; index < names.length; index++) {
      final settings = await SettingsManager.scoped(index);
      paths.add(await settings.getString(StorageKey.setman_gitDirPath));
    }
    final index = await plannerRepositoryIndex(uri.queryParameters['root'] ?? '', paths);
    if (index == null) {
      result = 'No configured GitSync repository owns this planner folder.';
    } else {
      final pagePath = uri.queryParameters['page'];
      if (pagePath == null || pagePath.isEmpty) {
        result = 'Could not identify the saved planner page. Open the editor and save again.';
      } else {
        final repositoryPath = await Directory(paths[index]).resolveSymbolicLinks();
        final resolvedPagePath = await File(pagePath).resolveSymbolicLinks();
        final relativePagePath = p.relative(resolvedPagePath, from: repositoryPath);
        if (!p.isWithin(repositoryPath, resolvedPagePath)) {
          result = 'The saved planner page is outside its configured GitSync repository.';
        } else {
          result = await pullThenPush(
            hasConflicts: () async => (await GitManager.getConflicting(index, 3)).isNotEmpty,
            pull: () => GitManager.downloadChanges(index, () {}),
            push: (filePaths) => GitManager.uploadChanges(index, () {}, filePaths),
            filePaths: [relativePagePath],
          );
        }
      }
    }
  } catch (_) {
    // GitSync records operation errors in its normal log. Avoid putting
    // credentials or remote URLs into the widget's status text.
  } finally {
    if (await HomeWidget.getWidgetData<String>(key) == request) {
      await HomeWidget.saveWidgetData<String>(resultKey, result);
      await HomeWidget.updateWidget(qualifiedAndroidName: 'com.viscouspot.gitsync.planner.PlannerWidget');
    }
  }
}
