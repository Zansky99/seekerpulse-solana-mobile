import app.seekerpulse.Core;

/** Desktop unit tests for the pure logic: javac + java, no Android needed. */
public class CoreTest {
    static int passed = 0;
    static void check(boolean cond, String name) {
        if (!cond) throw new AssertionError("FAIL: " + name);
        passed++;
        System.out.println("ok - " + name);
    }
    public static void main(String[] args) {
        check(Core.isBase58Address("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"), "BONK mint is base58");
        check(!Core.isBase58Address("0OIl-not-base58"), "invalid chars rejected");
        check(!Core.isBase58Address("short"), "short rejected");
        check("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263".equals(
            Core.extractAddress("solana:DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263?amount=1")),
            "extract from solana: URI");
        check("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263".equals(
            Core.extractAddress("check https://solscan.io/token/DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263 please")),
            "extract from shared text");
        check(Core.alertTriggered(101, 100, true), "above alert fires");
        check(!Core.alertTriggered(99, 100, true), "above alert waits");
        check(Core.alertTriggered(49, 50, false), "below alert fires");
        check(!Core.alertTriggered(0, 50, false), "zero price never fires");
        check("STEADY".equals(Core.verdict(59, 40.4, false, false, 2_000_000, 1_015_527)[0]),
            "BONK-like profile is STEADY/CAUTION boundary");
        check("RISKY".equals(Core.verdict(20, 85, true, true, 2_000, 120)[0]),
            "mint+freeze+concentration+thin liquidity is RISKY");
        check("CAUTION".equals(Core.verdict(55, 45, true, false, 80_000, 5_000)[0]),
            "active mint authority alone is CAUTION");
        check(Core.verdict(20, 85, true, true, 2_000, 120)[1].contains("freeze authority"),
            "verdict explains freeze authority");
        check("$57.54".equals(Core.fmtUsd(57.54)), "fmtUsd dollars");
        check("$1.51B".equals(Core.fmtUsd(1_512_274_337.0)), "fmtUsd billions");
        check("+3.25%".equals(Core.fmtPct(3.25)), "fmtPct positive");
        check("-1.57%".equals(Core.fmtPct(-1.57)), "fmtPct negative");
        System.out.println(passed + " tests passed");
    }
}
