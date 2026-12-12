package king.kongguilds.Gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class GUIHolder implements InventoryHolder {

    private final GUIType type;
    private final int page;
    private String guildName;
    private final java.util.Map<Integer,String> keys=new java.util.HashMap<>();
    public GUIHolder bind(String name){guildName=name;return this;}
    public String guildName(){return guildName;}
    public void key(int slot,String key){keys.put(slot,key);}
    public String key(int slot){return keys.get(slot);}

    public GUIHolder(GUIType type, int page) {
        this.type = type;
        this.page = page;
    }

    public GUIType getType() {
        return type;
    }

    public int getPage() {
        return page;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
