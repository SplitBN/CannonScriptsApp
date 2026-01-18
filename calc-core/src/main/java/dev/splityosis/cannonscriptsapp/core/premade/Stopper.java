package dev.splityosis.cannonscriptsapp.core.premade;

import dev.splityosis.cannonscriptsapp.core.*;
import dev.splityosis.cannonscriptsapp.core.meta.Param;
import dev.splityosis.cannonscriptsapp.core.meta.ScriptInfo;

import java.util.List;

@ScriptInfo(
        name = "Stopper",
        description = "Searches stopper power/tick combos...",
        author = "YourName",
        version = "1.2.0"
)
public class Stopper extends Script {

    @Param(help = "Initia dasd ask asdk asjd;pkasd;jlk")
    public double initialPos = 0.51f;
    public double initialVel = 0.8506111259039176;

    public int maxStopper = 1;
    public int minStopperTicks = 1;
    public int maxStopperTicks = 5;

    public int maxTicksAfterStopper = 6;

    public double maxVelAfterStopper = 0.08;

    public double ceiling = 254.02f;


    @Override
    public void run(ResultList resultsList) {

        List<State> initial = new CannonCalculator()
                .power(0, 5, initialPos, 0, 255, initialVel/0.98f)
                .projectile(0, 5, initialPos, 0, 255, initialVel/0.98f)
                .ceil(ceiling)
                .simulate(maxStopperTicks);

        for (int stopper = 0; stopper <= maxStopper; stopper++) {
            for (int stopperTick = minStopperTicks; stopperTick <= maxStopperTicks; stopperTick++) {

                State currentState = initial.get(stopperTick);

                List<State> afterStopper = new CannonCalculator()
                        .power(currentState.pos(), currentState.vel())
                        .projectile(currentState)
                        .powerAmount(stopper)
                        .ceil(ceiling)
                        .floatingPower(true)
                        .simulate(maxTicksAfterStopper-1);


                for (State state : afterStopper) {
                        if (Math.abs(state.vel().z()) < maxVelAfterStopper) { // Low enough velo

                            resultsList.addResult(
                                    new OrderedJSONObject()
                                            .put("Stopper", stopper)
                                            .put("Stopper ticks", stopperTick)
                                            .put("Stopping velocity", state.vel())
                                            .put("Stopping position", state.pos())
                                            .put("Ticks after stopper", state.tick())
                            );
                        }
                }
            }
        }

    }

    public static void main(String[] args) {
        new Stopper().runAndPrint();
    }
}
