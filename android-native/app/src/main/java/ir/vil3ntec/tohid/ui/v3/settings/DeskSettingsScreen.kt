package ir.vil3ntec.tohid.ui.v3.settings

import ir.vil3ntec.tohid.ui.v3.LocalDeskPreferences
import ir.vil3ntec.tohid.ui.v3.inDesktopWorkspace
import ir.vil3ntec.tohid.ui.desk.*
import ir.vil3ntec.tohid.core.i18n.StrSettingsHome
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.*
import ir.vil3ntec.tohid.core.i18n.Str
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import ir.vil3ntec.tohid.ui.v3.V3CurrentPane
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import ir.vil3ntec.tohid.ui.screens.SettingsLayout
import ir.vil3ntec.tohid.ui.screens.SettingsSearchIndex
import ir.vil3ntec.tohid.ui.v3.V3TwoPane
import ir.vil3ntec.tohid.ui.v3.nav.RouteScope
import ir.vil3ntec.tohid.ui.v3.settings.devices.DevicesScreen
import ir.vil3ntec.tohid.ui.v3.settings.sections.SettingsShotState

/**
 *  تنظیماتِ صفحهٔ پهن (کامپیوتر، تبلتِ افقی — `shell.wide`)، نسخهٔ دوم (۱۴۰۵/۰۸/۱۱): ستونِ آغاز همان صفحهٔ اولِ
 *  گوشی است — کادرِ جست‌وجو، شش دسته و پیوندِ «قابلیت‌ها» — و ستونِ پایان صفحهٔ دستهٔ انتخاب‌شده (همان بخش‌های کوتاه)؛
 *  زدنِ ردیف همان صفحهٔ گوشی (`SettingsPages`) را در ستونِ پایان باز می‌کند، با برگشت به صفحهٔ دسته. «دستگاه‌ها» همان
 *  صفحهٔ همهٔ دستگاه‌هاست. پیوندِ هر بخش (`settings/shop/app-lock`) همان بخش را باز می‌کند — بخشِ پنهان (A) و آزمایشی هم.
 *
 *  @param group دستهٔ باز (`SettingsLayout`) یا `SettingsPaths.FEATURES`
 *  @param section بخشی که صفحه‌اش باز باشد
 */
@Composable
internal fun RouteScope.DeskSettingsScreen(group: String? = null, section: String? = null) {
  val facts = rememberSettingsFacts(theme)
  val docs = rememberSearchDocs(facts)
  var query by rememberSaveable { mutableStateOf(SettingsShotState.query) }
  val start = group ?: section?.let(SettingsLayout::groupOf) ?: SettingsLayout.GROUPS.first().title
  var cat by rememberSaveable(group, section) { mutableStateOf(start) }
  var pick by rememberSaveable(group, section) { mutableStateOf(section?.takeIf { SettingsPages.of(it) != null }) }
  val openRow: (String) -> Unit = { key ->
    val link = SettingsLayout.LINKS[key]
    if (link != null) nav.open(link) else pick = key
  }
  fun open(d: SettingsSearchIndex.Doc) {
    when (d.kind) {
      SettingsSearchIndex.Kind.CATEGORY -> { cat = d.key; pick = null }
      SettingsSearchIndex.Kind.FEATURES -> { cat = SettingsPaths.FEATURES; pick = null }
      SettingsSearchIndex.Kind.SECTION -> { SettingsLayout.groupOf(d.key)?.let { cat = it }; openRow(d.key) }
      SettingsSearchIndex.Kind.EXTRA -> nav.open(d.key)
    }
  }
  //  e-desk-d1: ستونِ دسته‌ها (`DeskSize.settingsList`) روی سطحِ پوستهٔ کامپیوتر، صفحهٔ بخش روی زمینهٔ پنجره با پهنای خوانا
  val desktop = inDesktopWorkspace
  V3TwoPane(
    listWidth = ir.vil3ntec.tohid.ui.desk.DeskSize.settingsList,
    list = {
      if (desktop) {
        Column(Modifier.fillMaxSize().background(Desk.colors.app).padding(10.dp).deskCard(Desk.colors).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          DeskSearchField(query, { query = it }, StrSettingsHome.searchHint, Modifier.fillMaxWidth())
          DeskDivider()
          LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (query.isBlank()) {
              SettingsLayout.GROUPS.forEach { group ->
                item(key = group.title) {
                  PreferenceTab(SettingsLayout.groupLabel(group.title), SettingsPages.icon(group.title), cat == group.title) {
                    cat = group.title
                    pick = null
                  }
                }
              }
              item { DeskDivider(Modifier.padding(vertical = 6.dp)) }
              item(key = "features") {
                PreferenceTab(StrSettingsHome.features, Icons.Outlined.Extension, cat == SettingsPaths.FEATURES) {
                  cat = SettingsPaths.FEATURES
                  pick = null
                }
              }
            } else searchResults(SettingsSearchIndex.search(docs, query), query, ::open)
          }
        }
      } else {
        //  ستونِ دسته‌ها روی سطحِ پوسته، بی سربرگِ دوم: عنوانِ «تنظیمات» را سربرگِ کامپیوتر (`DeskHeader`) دارد و سربرگِ ستونِ
        //  باریک فقط «تنظ…» جا می‌داد. همان جست‌وجو، همان شش دسته (ردیفِ `NAV` ِ ۶۵r) و همان «قابلیت‌ها»
        androidx.compose.runtime.CompositionLocalProvider(ir.vil3ntec.tohid.ui.v3.LocalV3RowLook provides ir.vil3ntec.tohid.ui.v3.V3RowLook.NAV) {
          androidx.compose.foundation.lazy.LazyColumn(
            androidx.compose.ui.Modifier.fillMaxSize().background(ir.vil3ntec.tohid.ui.desk.Desk.colors.app),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
              horizontal = ir.vil3ntec.tohid.ui.desk.DeskSpace.x3,
              vertical = ir.vil3ntec.tohid.ui.desk.DeskSpace.x4,
            ),
          ) {
            item(key = "search") { SettingsSearchBox(query) { query = it } }
            if (query.isBlank()) {
              item(key = "home") { SettingsHomeCard(selected = cat) { cat = it; pick = null } }
              item(key = "features") { FeaturesLink { cat = SettingsPaths.FEATURES; pick = null } }
            } else {
              searchResults(SettingsSearchIndex.search(docs, query), query, ::open)
            }
          }
        }
      }
    },
    detail = {
      CompositionLocalProvider(LocalDeskPreferences provides desktop) {
        V3CurrentPane(cat to pick) { (c, key) ->
          when {
            //  «این چه می‌کند؟» بالای صفحهٔ همان بخش (`SettingsPageFrame`)؛ برگشت ⇐ صفحهٔ دسته
            key != null -> CompositionLocalProvider(LocalSettingsKey provides key) { SettingsPages.of(key)?.content?.invoke(this@DeskSettingsScreen, { pick = null }) }
            c == SettingsPaths.FEATURES -> FeaturesScreen(onBack = null, onOptions = { k -> SettingsLayout.groupOf(k)?.let { cat = it }; pick = k })
            c in SettingsLayout.GROUP_LINKS -> DevicesScreen(data, tab = null, onBack = null)
            else -> CategoryBody(c, facts, onBack = null, onRow = openRow, onExtra = { nav.open(it) })
          }
        }
      }
    },
  )
}

@Composable
private fun PreferenceTab(title: String, icon: ImageVector, active: Boolean, onOpen: () -> Unit) {
  val c = Desk.colors
  val ink = if (active) c.actionText else c.ink
  Row(
    Modifier.fillMaxWidth().heightIn(min = 40.dp)
      .deskClickable(label = title, shape = DeskRadius.controlShape, selected = active, selectedFill = c.action, onClick = onOpen)
      .semantics { selected = active }.padding(horizontal = 12.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(icon, null, Modifier.size(DeskSize.glyph), tint = ink)
    DeskBrief(title, Modifier.weight(1f), color = ink, style = if (active) DeskType.bodyStrong else DeskType.body)
  }
}
