import 'package:GitSync/api/manager/storage.dart';
import 'package:GitSync/global.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

//////////////////////////////////////////////////////////////////////////////
// Editor palettes
//
// These colors belong to the file editor. The palette controls the text,
// syntax highlights, and editing controls on a single reading surface.
//////////////////////////////////////////////////////////////////////////////

enum EditorTheme {
  followApp('Follow app', null),
  graphite('Graphite', EditorPalette(Color(0xFF191B1D), Color(0xFFE2E5E7), Color(0xFFA2A8AE), Color(0xFF9DCBFA), Color(0xFFB2D6C2))),
  ember('Ember', EditorPalette(Color(0xFF201D1B), Color(0xFFF0E8DF), Color(0xFFAEA298), Color(0xFFF4BC81), Color(0xFFE9A39A))),
  deepPine('Deep Pine', EditorPalette(Color(0xFF171D1B), Color(0xFFE1EBE5), Color(0xFFA0ADA6), Color(0xFFA3DFC0), Color(0xFFD8CA9A))),
  violetInk('Violet Ink', EditorPalette(Color(0xFF201D24), Color(0xFFECE7EF), Color(0xFFADA3B4), Color(0xFFD1B4EF), Color(0xFFF0ADC2)));

  const EditorTheme(this.label, this.palette);

  final String label;
  final EditorPalette? palette;

  EditorPalette? get activePalette => palette ?? (themeDarkMode.value ? graphite.palette : null);

  static EditorTheme fromStorage(String name) => values.firstWhere((theme) => theme.name == name, orElse: () => followApp);
}

class EditorPalette {
  const EditorPalette(this.background, this.text, this.muted, this.accent, this.secondaryAccent);

  final Color background;
  final Color text;
  final Color muted;
  final Color accent;
  final Color secondaryAccent;

  Color get selection => Color.alphaBlend(accent.withAlpha(40), background);
  Color get currentLine => Color.alphaBlend(text.withAlpha(10), background);

  Map<String, TextStyle> get syntax => {
    for (final token in ['root', 'variable', 'template-variable', 'params']) token: TextStyle(color: text),
    for (final token in ['comment', 'quote', 'meta', 'selector-id', 'selector-class']) token: TextStyle(color: muted),
    for (final token in ['title', 'section']) token: TextStyle(color: accent, fontWeight: FontWeight.w600),
    for (final token in ['keyword', 'selector-tag', 'tag', 'name', 'attribute', 'type', 'built_in', 'builtin-name', 'link'])
      token: TextStyle(color: accent),
    for (final token in ['string', 'symbol', 'bullet', 'code', 'number', 'literal', 'regexp']) token: TextStyle(color: secondaryAccent),
    'emphasis': TextStyle(fontStyle: FontStyle.italic),
    'strong': TextStyle(fontWeight: FontWeight.bold),
  };
}

//////////////////////////////////////////////////////////////////////////////
// Saved editor preference
//
// The repo manager already backs up app-wide settings. Its theme entry
// applies to every file and follows the app for older or unknown values.
//////////////////////////////////////////////////////////////////////////////

final editorThemeProvider = AsyncNotifierProvider<EditorThemePreference, EditorTheme>(EditorThemePreference.new);

class EditorThemePreference extends AsyncNotifier<EditorTheme> {
  @override
  Future<EditorTheme> build() async => EditorTheme.fromStorage(await repoManager.getString(StorageKey.repoman_editorTheme));

  Future<void> select(EditorTheme theme) async {
    final previous = state;
    state = const AsyncLoading<EditorTheme>().copyWithPrevious(previous);
    try {
      await repoManager.setString(StorageKey.repoman_editorTheme, theme.name);
      state = AsyncData(theme);
    } catch (_) {
      state = previous;
      rethrow;
    }
  }
}

//////////////////////////////////////////////////////////////////////////////
// Theme picker
//
// Each option shows heading, body, and list colors together on the actual
// editor background so readers can compare the palettes before choosing.
//////////////////////////////////////////////////////////////////////////////

class EditorThemeButton extends ConsumerWidget {
  const EditorThemeButton({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final colours = context.colours;
    final preference = ref.watch(editorThemeProvider);
    final currentTheme = preference.valueOrNull;
    return IconButton(
      tooltip: 'Editor theme',
      color: colours.primaryLight,
      icon: const Icon(Icons.palette_outlined),
      onPressed: preference.isLoading || currentTheme == null
          ? null
          : () async {
              final selected = await showDialog<EditorTheme>(
                context: context,
                builder: (context) => Theme(
                  data: ThemeData(
                    colorScheme: ColorScheme.fromSeed(
                      seedColor: const Color(0xFF808080),
                      brightness: colours.darkMode ? Brightness.dark : Brightness.light,
                      dynamicSchemeVariant: DynamicSchemeVariant.monochrome,
                    ),
                  ),
                  child: SimpleDialog(
                    backgroundColor: colours.secondaryDark,
                    title: const Text('Editor theme'),
                    children: [
                      SimpleDialogOption(
                        onPressed: () => Navigator.pop(context, EditorTheme.followApp),
                        child: _ThemeLabel(theme: EditorTheme.followApp, selected: currentTheme == EditorTheme.followApp),
                      ),
                      for (final theme in EditorTheme.values.skip(1))
                        SimpleDialogOption(
                          onPressed: () => Navigator.pop(context, theme),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.stretch,
                            children: [
                              _ThemeLabel(theme: theme, selected: theme == currentTheme),
                              _ThemePreview(palette: theme.palette!),
                            ],
                          ),
                        ),
                    ],
                  ),
                ),
              );
              if (selected == null || selected == currentTheme || !context.mounted) return;
              try {
                await ref.read(editorThemeProvider.notifier).select(selected);
              } catch (_) {
                if (!context.mounted) return;
                ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Could not save the editor theme.')));
              }
            },
    );
  }
}

class _ThemeLabel extends StatelessWidget {
  const _ThemeLabel({required this.theme, required this.selected});

  final EditorTheme theme;
  final bool selected;

  @override
  Widget build(BuildContext context) => Semantics(
    selected: selected,
    child: Row(
      children: [
        Expanded(child: Text(theme.label)),
        Icon(selected ? Icons.radio_button_checked : Icons.radio_button_unchecked, size: 20),
      ],
    ),
  );
}

class _ThemePreview extends StatelessWidget {
  const _ThemePreview({required this.palette});

  final EditorPalette palette;

  @override
  Widget build(BuildContext context) => ExcludeSemantics(
    child: Container(
      margin: const EdgeInsets.only(top: 6),
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
      decoration: BoxDecoration(color: palette.background, borderRadius: BorderRadius.circular(8)),
      child: Text.rich(
        TextSpan(
          children: [
            TextSpan(text: '# Heading\n', style: palette.syntax['section']),
            TextSpan(text: '- ', style: palette.syntax['bullet']),
            const TextSpan(text: 'Body text'),
          ],
        ),
        style: TextStyle(fontFamily: 'RobotoMono', fontSize: 13, height: 1.4, color: palette.text),
      ),
    ),
  );
}
