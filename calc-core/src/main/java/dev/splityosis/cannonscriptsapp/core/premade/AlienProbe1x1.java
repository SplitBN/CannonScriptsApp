package dev.splityosis.cannonscriptsapp.core.premade;

import dev.splityosis.cannonscriptsapp.core.*;
import dev.splityosis.cannonscriptsapp.core.meta.Param;
import dev.splityosis.cannonscriptsapp.core.meta.ScriptInfo;
import org.json.JSONObject;

import java.util.List;

@ScriptInfo(
        name = "Alien Probe 1x1",
        description = "Finds stopper and hammer ratios for alien probes that 1x1 and works in every condition",
        author = "SplitYoSis",
        version = "1.0"
)
public class AlienProbe1x1 extends Script {

    // Stopper input
    public double initialPos = 0.51f;
    //    public double initialVel = 0.8311242364180169;
    public double initialVel = 0.8506111259039176;
//    public double initialVel = 0.5590601510195062;

    public int maxStopper = 14;
    public int minStopperTicks = 1;
    public int maxStopperTicks = 3;

    public int maxHammer = 60;
    public int maxHammerTicks = 6; // After stopper

    @Param (
            help = "The block coordinate it should stack at"
    )
    public int stackPos = 1;
    public int minRevHybridHeight = 30;
    @Param (
            help = "Rules out ratios that dont stack above this Y level (assuming revving to 255)"
    )
    public int worksDownTo = 120;

    @Override
    public void run(ResultList resultsList) {

        Stopper stopper = new Stopper();
        stopper.initialPos = initialPos;
        stopper.initialVel = initialVel;
        stopper.maxStopper = maxStopper;
        stopper.minStopperTicks = minStopperTicks;
        stopper.maxStopperTicks = maxStopperTicks;
        stopper.maxTicksAfterStopper = maxHammerTicks;
        stopper.ceiling = 254.02f;
        stopper.maxVelAfterStopper = 1;

        ResultList stopperResults = stopper.run();


        for (JSONObject stopperResult : stopperResults.getResults()) {
            Vector3 hammerPos = (Vector3) stopperResult.get("Stopping position");
            Vector3 hammerVel = (Vector3) stopperResult.get("Stopping velocity");

            // Sand gets to move one more time due to ooe
            State sandBeforeHammer = new CannonCalculator()
                    .projectile(hammerPos, hammerVel)
                    .powerAmount(0)
                    .ceil(254.02f)
                    .simulate(1)
                    .get(1);

//            System.out.println("sand: " + sandBeforeHammer);
//            System.out.println("hammer: " + new State(1, hammerPos, hammerVel));

            for (int hammer = 0; hammer <= maxHammer; hammer++) {

                List<State> sandAfterHammerStates =
                        new CannonCalculator()
                                .power(hammerPos, hammerVel)
                                .projectile(sandBeforeHammer)
                                .powerAmount(hammer)
                                .floatingPower(true)
                                .ceil(254.02f)
                                .simulate(20);

//                List<State> sandAfterHammerWithWallStates =
//                        new CannonCalculator()
//                                .power(hammerPos, hammerVel)
//                                .projectile(sandBeforeHammer)
//                                .positiveZWall(stackPos + 0.51f)
//                                .wallOnlyForSwing(true)
//                                .powerAmount(hammer)
//                                .floatingPower(true)
//                                .ceil(254.02f)
//                                .simulate(20);

                State sandAfterHammer = sandAfterHammerStates.get(1);
//                State sandAfterHammerWithWall = sandAfterHammerWithWallStates.get(1);

                List<State> oneShotAfterHammerStates =
                        new CannonCalculator()
                                .power(hammerPos, hammerVel)
                                .projectile(hammerPos, hammerVel)
                                .powerAmount(hammer)
                                .floatingPower(true)
                                .ceil(254.02f)
                                .simulate(20);

                State oneShotAfterHammer = oneShotAfterHammerStates.get(1);

                if (sandAfterHammer.vel().y() > -8 /** || sandAfterHammerWithWall.vel().y() > -8 **/) continue; // Stacking 8 atleast
                if (sandAfterHammer.pos().blockZ() != stackPos /** || sandAfterHammerWithWall.pos().blockZ() != stackPos **/) continue; // In right block

                // Check if sand is starting to stack from a 1x1
                if (sandAfterHammer.pos().decimalZ() > 0.51f) continue;
//                if (sandAfterHammerWithWall.pos().decimalZ() > 0.51f) continue;

                if (sandBeforeHammer.pos().blockZ() != sandAfterHammer.pos().blockZ()) continue;
                if (sandBeforeHammer.pos().blockY() > 253) continue;

                double oneshotStopperZ = oneShotAfterHammer.pos().z() + oneShotAfterHammer.vel().z();
                if (oneShotAfterHammer.vel().y() <= 0 && oneshotStopperZ < stackPos + 0.5 && oneshotStopperZ > stackPos - 0.5)  continue; // Make sure oneshot sand is going upwards

                int stackZ = sandAfterHammer.pos().blockZ();
                int lowestY = sandAfterHammer.pos().blockY();
//                int lowestYWithWall = sandAfterHammerWithWall.pos().blockY();

                for (int i = 2; i < sandAfterHammerStates.size(); i++) {
                    State t = sandAfterHammerStates.get(i);
//                    State tW = sandAfterHammerWithWallStates.get(i);

                    if (t.pos().blockZ() != stackZ /** || tW.pos().blockZ() != stackZ **/)
                        break;

                    if (t.pos().decimalZ() > 0.51f /** || tW.pos().decimalZ() > 0.51f **/)
                        break;

                    lowestY = t.pos().blockY();
//                    lowestYWithWall = tW.pos().blockY();
                }

//                lowestY = Math.max(lowestY, lowestYWithWall);

                if (lowestY >= worksDownTo) continue;
                int stackAmount = 253 - sandAfterHammer.pos().blockY() + 1;


                // Rev hybrid check (interaction with a probe defense)
                List<State> revHybridStates =
                        new CannonCalculator()
                                .power(hammerPos.setZ(0), hammerVel.setZ(0))
                                .projectile(sandBeforeHammer.pos().setZ(0), sandBeforeHammer.vel().setZ(0))
                                .powerAmount(hammer)
                                .floatingPower(true)
                                .ceil(254.02f)
                                .simulate(1);

                List<State> oneShotRevHybridStates =
                        new CannonCalculator()
                                .power(hammerPos.setZ(0), hammerVel.setZ(0))
                                .projectile(hammerPos.setZ(0), hammerVel.setZ(0))
                                .powerAmount(hammer)
                                .floatingPower(true)
                                .ceil(254.02f)
                                .simulate(1);

                State oneShotRevHybrid = oneShotRevHybridStates.get(1);

                State revHybrid = revHybridStates.get(1);
                int revHybridHeight = 253 - revHybrid.pos().blockY();
                if (revHybridHeight < minRevHybridHeight) continue;

                stopperResult
                        .put("Hammer amount", hammer)
                        .put("Hammer ticks (after stopper)", stopperResult.get("Ticks after stopper"))
                        .put("Sand pos after hammer", sandAfterHammer.pos())
                        .put("Sand vel after hammer", sandAfterHammer.vel())
                        .put("Oneshot pos after hammer (Probe)", oneShotAfterHammer.pos())
                        .put("Oneshot vel after hammer (Probe)", oneShotAfterHammer.vel())
                        .put("Oneshot pos after hammer (Rev hybrid)", oneShotRevHybrid.pos())
                        .put("Oneshot vel after hammer (Rev hybrid)", oneShotRevHybrid.vel())
                        .put("Stacks", stackAmount)
                        .put("Stacks down to Y", lowestY)
                        .put("Rev hybrid height", revHybridHeight)
                        .put("Works good", true);

                resultsList.addResult(stopperResult);

            }
        }

    }

    public static void main(String[] args) {
        new AlienProbe1x1().runAndPrint();
    }

}
