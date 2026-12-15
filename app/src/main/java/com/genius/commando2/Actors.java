package com.genius.commando2;

final class Actors {
    private Actors() {}

    static float hp(int id, int difficulty) {
        switch (id) {
            case 489:
            case 1809:
            case 3794:
            case 4574:
            case 4909:
            case 5723:
            case 6518:
                return Float.POSITIVE_INFINITY;
            case 1806:
            case 4266:
            case 4273:
            case 4573:
            case 5664:
                return 15.0f * (difficulty + 1);
            case 1827:
            case 1839:
                return 5f;
            case 1835:
            case 3472:
                return 10f;
            case 1847:
            case 4281:
            case 6534:
            case 6560:
                return 15f;
            case 1887:
                return 50.0f * (difficulty + 1);
            case 2741:
            case 4339:
                return 1.5f * (difficulty + 1);
            case 2869:
            case 3372:
            case 6128:
                return 10.0f * (difficulty + 1);
            case 3093:
            case 3359:
            case 4232:
            case 5589:
            case 6435:
                return 75.0f * (difficulty + 1);
            case 3193:
            case 3463:
            case 4581:
                return 25.0f * (difficulty + 1);
            case 3269:
                return 350.0f * (difficulty + 1);
            case 3298:
                return 30f;
            case 3382:
            case 4565:
            case 5080:
            case 5177:
            case 5620:
            case 5644:
            case 6510:
                return 5.0f * (difficulty + 1);
            case 3386:
            case 6568:
                return 50f;
            case 3388:
            case 4252:
            case 5567:
                return 3.0f * (difficulty + 1);
            case 3792:
                return 40.0f * (difficulty + 1);
            case 3984:
            case 6580:
                return 400.0f * (difficulty + 1);
            case 4237:
                return 500.0f * (difficulty + 1);
            case 4249:
                return 1.0f * (difficulty + 1);
            case 4335:
            case 4985:
            case 5775:
                return 30.0f * (difficulty + 1);
            case 4346:
            case 4353:
            case 4360:
                return 4f;
            case 4508:
                return 90.0f * (difficulty + 1);
            case 4804:
                return 60f;
            case 4838:
                return 0f;
            case 5257:
            case 6763:
                return 800.0f * (difficulty + 1);
            case 5720:
            case 6122:
            case 6474:
            case 6629:
                return 600.0f * (difficulty + 1);
            case 5747:
            case 5761:
                return 100.0f * (difficulty + 1);
            case 5806:
                return 0.0f * (difficulty + 1);
            case 6245:
                return 6.0f * (difficulty + 1);
            case 6314:
                return 8.0f * (difficulty + 1);
            case 6415:
                return 150.0f * (difficulty + 1);
            case 6674:
                return 1000.0f * (difficulty + 1);
            default: return 1;
        }
    }

    static float speed(int id) {
        switch (id) {
            case 1806:
            case 5080:
            case 5177:
            case 5567:
            case 6245:
            case 6314:
            case 6415:
                return 6f;
            case 2741:
            case 2869:
            case 3193:
            case 3269:
            case 3372:
                return 5f;
            case 3093:
            case 3984:
            case 6128:
                return 8f;
            case 3382:
                return 4f;
            case 3463:
            case 3792:
            case 4508:
            case 4985:
                return 7f;
            case 4252:
            case 4573:
                return 3f;
            case 4266:
            case 4273:
                return 13f;
            default: return 0;
        }
    }

    static int score(int id) {
        switch (id) {
            case 489:
            case 1809:
            case 3794:
            case 4573:
            case 4574:
            case 4909:
            case 5723:
            case 5747:
            case 5761:
            case 5775:
            case 5806:
            case 6415:
            case 6518:
                return 0;
            default: return 10;
        }
    }

    static int cooldown(int id) {
        switch (id) {
            case 2741:
            case 3193:
            case 3463:
            case 5080:
            case 5177:
            case 5567:
                return 30;
            case 2869:
            case 3388:
            case 5644:
            case 6245:
                return 20;
            case 3093:
            case 3359:
            case 4232:
            case 5589:
            case 6435:
                return 50;
            case 3792:
                return 60;
            case 3984:
            case 4508:
                return 15;
            case 6314:
                return 25;
            case 6580:
            case 6629:
                return 80;
            case 6674:
                return 150;
            case 6763:
                return 40;
            default: return 35;
        }
    }

    static boolean hostile(int id) {
        switch (id) {
            case 1887:
            case 2741:
            case 2869:
            case 3093:
            case 3193:
            case 3269:
            case 3359:
            case 3382:
            case 3388:
            case 3463:
            case 3472:
            case 3792:
            case 3984:
            case 4232:
            case 4249:
            case 4252:
            case 4339:
            case 4508:
            case 4565:
            case 4573:
            case 4581:
            case 4985:
            case 5080:
            case 5177:
            case 5257:
            case 5567:
            case 5589:
            case 5620:
            case 5644:
            case 5664:
            case 5720:
            case 5747:
            case 5761:
            case 5775:
            case 6122:
            case 6128:
            case 6245:
            case 6314:
            case 6415:
            case 6435:
            case 6474:
            case 6580:
            case 6629:
            case 6674:
            case 6763:
                return true;
            default: return false;
        }
    }

    static int projectile(int id) {
        switch (id) {
            case 1887:
                return 1856;
            case 2741:
            case 2869:
            case 3193:
            case 3269:
            case 3388:
            case 3463:
            case 3792:
            case 4252:
            case 4581:
            case 5080:
            case 5177:
            case 5257:
            case 5567:
            case 5720:
            case 6122:
                return 2728;
            case 3093:
                return 3092;
            case 3359:
            case 4232:
            case 5589:
            case 6435:
            case 6474:
            case 6763:
                return 3358;
            case 3984:
                return 3983;
            case 4339:
                return 2735;
            case 6128:
            case 6580:
                return 6121;
            case 6245:
                return 6244;
            case 6314:
                return 6313;
            case 6415:
                return 6414;
            case 6629:
                return 6628;
            case 6674:
                return 6670;
            default: return 0;
        }
    }

}
