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

Future<void> runPlannerRepositoryAction(Uri uri) async {
  final widget = int.tryParse(uri.queryParameters['widget'] ?? '');
  final request = uri.queryParameters['request'];
  final operation = uri.queryParameters['operation'];
  if (widget == null || request == null || operation == null) return;
  // The background receiver can be invoked externally. Only a request created
  // by the planner's confirmation dialog may operate on a repository.
  final key = 'planner_sync_request_$widget';
  if (await HomeWidget.getWidgetData<String>(key) != request ||
      await HomeWidget.getWidgetData<String>('planner_sync_status_$widget') != 'Working...') return;
  var result = operation == 'push' ? 'Push failed. Open GitSync for details.' : 'Pull failed. Open GitSync for details.';
  try {
    if (operation != 'push' && operation != 'pull') return;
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
      final changed = operation == 'push' ? await GitManager.uploadChanges(index, () {}) : await GitManager.downloadChanges(index, () {});
      if (changed == true) {
        result = operation == 'push' ? 'Push complete' : 'Pull complete';
      } else if (changed == false) {
        result = operation == 'push' ? 'Nothing pushed. Check GitSync if changes remain.' : 'Pull made no changes or needs attention.';
      }
    }
  } catch (_) {
    // GitSync records operation errors in its normal log. Avoid putting
    // credentials or remote URLs into the widget's status text.
  } finally {
    if (await HomeWidget.getWidgetData<String>(key) == request) {
      await HomeWidget.saveWidgetData<String>('planner_sync_status_$widget', result);
      await HomeWidget.updateWidget(qualifiedAndroidName: 'com.viscouspot.gitsync.planner.PlannerWidget');
    }
  }
}
