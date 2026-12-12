package king.kongguilds.Manager;
import king.kongguilds.Model.Guild;
import king.kongguilds.Model.Member;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.UUID;
import java.util.Locale;

public final class GuildPermissions {
    public enum Action {
        INVITE(2), KICK(3), APPROVE(4), DONATE(1), REQUEST(1), EDIT_RANK(4), UPGRADE(4), EDIT_INFO(4), TRANSFER(5), DISBAND(5);
        final int minimum;
        Action(int minimum){this.minimum=minimum;}
        public String key(){return name().toLowerCase(Locale.ROOT).replace('_','-');}
    }
    private final JavaPlugin plugin;
    public GuildPermissions(JavaPlugin plugin){this.plugin=plugin;}
    public Guild.RankType rank(Guild g,UUID id){
        if(g==null||id==null||!g.hasMember(id))return null;
        if(id.equals(g.getLeader()))return Guild.RankType.LEADER;
        Guild.RankType rank=Guild.RankType.parse(g.getMembers().get(id).getRank());
        return rank==Guild.RankType.LEADER?Guild.RankType.COLEADER:rank;
    }
    public boolean allows(Guild g,UUID id,Action action){
        Guild.RankType rank=rank(g,id);if(rank==null)return false;
        if(rank==Guild.RankType.LEADER)return true;
        if(action==Action.TRANSFER||action==Action.DISBAND)return false;
        return plugin.getConfig().getBoolean("ranks."+rank.name().toLowerCase(Locale.ROOT)+".permissions."+action.key(),rank.getLevel()>=action.minimum);
    }
    public boolean outranks(Guild g,UUID actor,UUID target){
        Guild.RankType a=rank(g,actor),b=rank(g,target);
        return a!=null&&b!=null&&!actor.equals(target)&&!target.equals(g.getLeader())&&a.getLevel()>b.getLevel();
    }
    public int limit(Guild g){
        int limit=plugin.getConfig().getInt("member-limit.default",10);
        for(int i=1;i<=Math.min(g.getLevel(),10000);i++)if(plugin.getConfig().contains("member-limit.levels."+i))limit=plugin.getConfig().getInt("member-limit.levels."+i);
        return Math.max(1,limit);
    }
    public String display(Guild.RankType rank){return plugin.getConfig().getString("ranks."+rank.name().toLowerCase(Locale.ROOT)+".display-name",rank.getDisplayName());}
}
