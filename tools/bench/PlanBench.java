import com.zmftech.omniverse.core.*;
import com.zmftech.omniverse.core.data.OmniStats;
import java.util.concurrent.*;
public class PlanBench {
  public static void main(String[] a) throws Exception {
    var m = CoreTests.class.getDeclaredMethod("env", boolean.class); m.setAccessible(true);
    Object env = m.invoke(null, true);
    var pm = env.getClass().getDeclaredMethod("planner"); pm.setAccessible(true); var pl = (com.zmftech.omniverse.core.plan.ChunkPlanner) pm.invoke(env);
    // warm up
    for (int x=-3;x<3;x++) for (int z=-3;z<3;z++) pl.plan(x+100,z+100).get();
    long t=System.nanoTime(); int n=0;
    java.util.List<CompletableFuture<?>> fs=new java.util.ArrayList<>();
    for (int x=-10;x<10;x++) for (int z=-10;z<10;z++){ fs.add(pl.plan(x,z)); n++; }
    for (var f: fs) f.get();
    double s=(System.nanoTime()-t)/1e9;
    System.out.printf("planned %d chunks in %.2fs -> %.1f chunks/s wall, avg CPU %.2f ms/chunk, cores=%d%n", n, s, n/s, OmniStats.avgPlanMillis(), Runtime.getRuntime().availableProcessors());
    System.exit(0);
  }
}
