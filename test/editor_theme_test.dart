import 'package:GitSync/api/manager/storage.dart';
import 'package:GitSync/global.dart';
import 'package:GitSync/ui/editor/editor_theme.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';

//////////////////////////////////////////////////////////////////////////////
// Editor theme readability and persistence
//
// These checks cover the contrast that was missing from the dark editor
// and confirm that choosing a preview saves the file-wide preference.
//////////////////////////////////////////////////////////////////////////////

void main() {
  test('every dark palette has readable text even on the selected line', () {
    for (final theme in EditorTheme.values.skip(1)) {
      final palette = theme.palette!;
      for (final background in [palette.background, palette.currentLine, palette.selection]) {
        for (final color in [palette.text, palette.muted, palette.accent, palette.secondaryAccent]) {
          final contrast = (color.computeLuminance() + 0.05) / (background.computeLuminance() + 0.05);
          expect(contrast, greaterThanOrEqualTo(4.5), reason: theme.label);
        }
      }
    }
    expect(EditorTheme.fromStorage('unknown'), EditorTheme.followApp);
  });

  testWidgets('the picker saves a theme and marks it selected on reopening', (tester) async {
    FlutterSecureStorage.setMockInitialValues({});
    final container = ProviderContainer();
    addTearDown(container.dispose);
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: const MaterialApp(home: Scaffold(body: EditorThemeButton())),
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Editor theme'));
    await tester.pumpAndSettle();

    for (final theme in EditorTheme.values) {
      expect(find.text(theme.label), findsOneWidget);
    }
    final dialog = tester.widget<SimpleDialog>(find.byType(SimpleDialog));
    for (final label in ['Editor theme', ...EditorTheme.values.map((theme) => theme.label)]) {
      final textColor = DefaultTextStyle.of(tester.element(find.text(label))).style.color!;
      final contrast = (textColor.computeLuminance() + 0.05) / (dialog.backgroundColor!.computeLuminance() + 0.05);
      expect(contrast, greaterThanOrEqualTo(4.5), reason: label);
    }
    await tester.tap(find.text('Violet Ink'));
    await tester.pumpAndSettle();

    expect(await repoManager.getString(StorageKey.repoman_editorTheme), EditorTheme.violetInk.name);
    container.invalidate(editorThemeProvider);
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Editor theme'));
    await tester.pumpAndSettle();

    final selection = find.ancestor(of: find.text('Violet Ink'), matching: find.byType(Semantics)).evaluate();
    expect(selection.any((element) => (element.widget as Semantics).properties.selected == true), isTrue);
  });
}
