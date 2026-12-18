package zxc.iconic.xenon.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.view.View;

import org.telegram.messenger.R;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;

import zxc.iconic.xenon.NekoConfig;

public class SnowSettingsActivity extends BaseNekoSettingsActivity {
    private static final int ENABLE = 1, ACCUMULATION = 2, MESSAGES = 3, PHYSICS = 4;
    private static final int DENSITY = 5, DEPTH = 6, MELT = 7, BACKGROUND = 8, EVERYWHERE = 9;

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.SnowInChats);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asCheck(ENABLE, getString(R.string.ChatSnowEnable)).setChecked(NekoConfig.snowInChats));
        items.add(UItem.asShadow(null));
        if (!NekoConfig.snowInChats) return;
        items.add(UItem.asCheck(BACKGROUND, getString(R.string.ChatSnowBackground)).setChecked(NekoConfig.snowBackground));
        if (NekoConfig.snowBackground) {
            items.add(UItem.asCheck(EVERYWHERE, getString(R.string.SnowEverywhere)).setChecked(NekoConfig.snowEverywhere));
        }
        if (NekoConfig.snowBackground || NekoConfig.snowAccumulation) {
            items.add(slider(DENSITY, R.string.ChatSnowDensity, 10, 100, NekoConfig.snowDensity, "%"));
        }
        items.add(UItem.asCheck(ACCUMULATION, getString(R.string.ChatSnowAccumulation)).setChecked(NekoConfig.snowAccumulation));
        if (NekoConfig.snowAccumulation) {
            items.add(UItem.asCheck(MESSAGES, getString(R.string.ChatSnowMessages)).setChecked(NekoConfig.snowMessages));
            items.add(UItem.asCheck(PHYSICS, getString(R.string.ChatSnowPhysics)).setChecked(NekoConfig.snowPhysics));
            items.add(slider(DEPTH, R.string.ChatSnowDepth, 1, 12, NekoConfig.snowDepth, " dp"));
            items.add(slider(MELT, R.string.ChatSnowMelt, 0, 100, NekoConfig.snowMelt, "%"));
        }
        items.add(UItem.asShadow(null));
    }

    private UItem slider(int id, int title, int min, int max, int current, String unit) {
        SeekbarConfig config = new SeekbarConfig(getString(title), min + unit, max + unit, min, max, value -> {
            int amount = Math.round(value);
            if (id == DENSITY) NekoConfig.snowDensity = amount;
            if (id == DEPTH) NekoConfig.snowDepth = amount;
            if (id == MELT) NekoConfig.snowMelt = amount;
            NekoConfig.saveSnowSettings();
        });
        config.valueFormatter = value -> value + unit;
        return SeekbarCellFactory.of(id, config, current);
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ENABLE: NekoConfig.toggleSnowInChats(); break;
            case EVERYWHERE: NekoConfig.snowEverywhere = !NekoConfig.snowEverywhere; break;
            case BACKGROUND: NekoConfig.snowBackground = !NekoConfig.snowBackground; break;
            case ACCUMULATION: NekoConfig.snowAccumulation = !NekoConfig.snowAccumulation; break;
            case MESSAGES: NekoConfig.snowMessages = !NekoConfig.snowMessages; break;
            case PHYSICS: NekoConfig.snowPhysics = !NekoConfig.snowPhysics; break;
            default: return;
        }
        if (item.id != ENABLE) NekoConfig.saveSnowSettings();
        listView.adapter.update(true);
        if (getParentLayout() != null) getParentLayout().getView().invalidate();
    }
}
