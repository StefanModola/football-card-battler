package engine;

import model.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Heuristic AI opponent capable of playing full turns headlessly ({@link #playTurn(MatchEngine)})
 * or one animated action at a time ({@link #playNextAction(MatchEngine)}) with structured
 * {@link BotAction} telemetry for the Swing Arena and Demo Mode.
 *
 * @author Modola Stefan
 * @version 1.0
 */
public class BotOpponent {
    public enum ActionKind {
        DEPLOY_UNIT,
        CAST_SPELL,
        MANAGER_POWER,
        ATTACK_UNIT,
        ATTACK_GOAL,
        END_TURN
    }

    public static class BotAction {
        private final ActionKind kind;
        private final AbstractCard cardPlayed;
        private final PlayerUnitCard attacker;
        private final Targetable target;
        private final int primaryValue;
        private final int counterValue;
        private final String title;
        private final String detail;

        public BotAction(
                ActionKind kind,
                AbstractCard cardPlayed,
                PlayerUnitCard attacker,
                Targetable target,
                int primaryValue,
                int counterValue,
                String title,
                String detail)
        {
            this.kind = kind;
            this.cardPlayed = cardPlayed;
            this.attacker = attacker;
            this.target = target;
            this.primaryValue = primaryValue;
            this.counterValue = counterValue;
            this.title = title;
            this.detail = detail;
        }

        public ActionKind getKind() { return kind; }
        public AbstractCard getCardPlayed() { return cardPlayed; }
        public PlayerUnitCard getAttacker() { return attacker; }
        public Targetable getTarget() { return target; }
        public int getPrimaryValue() { return primaryValue; }
        public int getCounterValue() { return counterValue; }
        public String getTitle() { return title; }
        public String getDetail() { return detail; }
    }

    private BotAction lastAction;

    public BotAction getLastAction()
    {
        return lastAction;
    }

    public void playTurn(MatchEngine engine)
    {
        if(engine==null)
        {
            throw new IllegalArgumentException("Opponent not created correctly");
        }
        if(engine.isMatchOver())
        {
            return;
        }
        while (playNextAction(engine)) {
            // Execute all bot actions in sequence for headless play
        }
    }

    /**
     * Executes a single Bot action (play 1 card, use Manager power, make 1 attack, or end turn)
     * so the Swing UI can animate each Bot move step-by-step.
     * Returns true if the Bot still has more actions to check this turn; false once its turn ends.
     */
    public boolean playNextAction(MatchEngine engine)
    {
        if (engine == null) {
            throw new IllegalArgumentException("MatchEngine cannot be null");
        }
        lastAction = null;
        if (engine.isMatchOver()) {
            return false;
        }
        if (playOneCard(engine)) {
            return true;
        }
        if (tryUseManagerPower(engine)) {
            return true;
        }
        if (performOneAttack(engine)) {
            return true;
        }
        if (!engine.isMatchOver()) {
            lastAction = new BotAction(
                    ActionKind.END_TURN, null, null, null, 0, 0,
                    "BOT ENDED TURN", "Your turn begins!");
            engine.endTurn();
        }
        return false;
    }
    private boolean requiresTarget (EffectType type)
    {
        return type==EffectType.BUFF_ATTACK || type==EffectType.BUFF_BOTH || type==EffectType.BUFF_STAMINA || type==EffectType.DAMAGE || type==EffectType.HEAL_STAMINA;
    }
    private Targetable chooseEffectTarget(PlayerState active, PlayerState opponent, EffectType type, int effectValue, Position filter)
    {
        switch(type)
        {
            case DAMAGE ->
            {
                // Prefer a lethal kill on the highest-OVR enemy unit that this damage can finish off
                PlayerUnitCard bestKill = null;
                for (PlayerUnitCard enemy : opponent.getPitch()) {
                    if (filter != null && enemy.getPosition() != filter) {
                        continue;
                    }
                    if (enemy.getCurrentStamina() <= effectValue) {
                        if (bestKill == null || enemy.getOverallRating() > bestKill.getOverallRating()) {
                            bestKill = enemy;
                        }
                    }
                }
                if (bestKill != null) {
                    return bestKill;
                }
                PlayerUnitCard bestEnemy = findHighestOvrUnit(opponent.getPitch(), filter);
                if (bestEnemy != null) {
                    return bestEnemy;
                }
                return (filter == null) ? opponent.getGoal() : null;
            }
            case HEAL_STAMINA -> {
                PlayerUnitCard mostDamaged = null;
                int maxMissing = 0;
                for (PlayerUnitCard unit : active.getPitch()) {
                    if (filter != null && unit.getPosition() != filter) {
                        continue;
                    }
                    int missing = unit.getEffectiveMaxStamina() -
                            unit.getCurrentStamina();
                    if (missing > maxMissing) {
                        maxMissing = missing;
                        mostDamaged = unit;
                    }
                }
                return mostDamaged;
            }
            case BUFF_ATTACK, BUFF_STAMINA, BUFF_BOTH -> {
                return findHighestOvrUnit(active.getPitch(), filter);
            }
            default -> {
                return null;
            }
        }
    }
    private PlayerUnitCard findHighestOvrUnit(List<PlayerUnitCard> pitch, Position filter)
    {
        PlayerUnitCard best=null;
        for(PlayerUnitCard card:pitch)
        {
            if(filter!=null && card.getPosition()!=filter)
            {
                continue;
            }
            if(best==null || card.getOverallRating()>best.getOverallRating())
            {
                best=card;
            }
        }
        return best;
    }

    private boolean playOneCard(MatchEngine engine)
    {
        if (engine.isMatchOver()) {
            return false;
        }
        PlayerState active = engine.getMatchState().getActivePlayer();
        PlayerState opponent = engine.getMatchState().getInactivePlayer();

        AbstractCard bestCard = null;
        Targetable bestTarget = null;
        int bestPriority = Integer.MIN_VALUE;
        boolean needDefense = (active.getGoal().getCurrentHp() + active.getGoal().getShield()) <= 10
                && !active.hasInterceptorOnPitch();

        for (AbstractCard card : active.getHand()) {
            if (card.getEnergyCost() > active.getCurrentEnergy()) {
                continue;
            }

            Targetable candidateTarget = null;
            if (card instanceof PlayerUnitCard) {
                PlayerUnitCard unit = (PlayerUnitCard) card;
                if (!active.canDeployUnit()) {
                    continue;
                }
                if (unit.hasKeyword(Keyword.ON_DEPLOY) && requiresTarget(unit.getEffectType())) {
                    candidateTarget = chooseEffectTarget(active, opponent, unit.getEffectType(), unit.getEffectValue(), null);
                    if (candidateTarget == null && isBuffEffect(unit.getEffectType())) {
                        candidateTarget = unit;
                    }
                    if (candidateTarget == null) {
                        continue;
                    }
                }
            } else if (card instanceof TacticSpellCard) {
                TacticSpellCard spell = (TacticSpellCard) card;
                if (requiresTarget(spell.getEffectType())) {
                    candidateTarget = chooseEffectTarget(
                            active, opponent, spell.getEffectType(), spell.getEffectValue(), spell.getTargetPositionFilter());
                    if (candidateTarget == null) {
                        continue;
                    }
                }
            }

            int priority = card.getEnergyCost();
            if (needDefense && card instanceof PlayerUnitCard && ((PlayerUnitCard) card).hasKeyword(Keyword.INTERCEPTOR)) {
                priority += 10;
            }

            if (bestCard == null || priority > bestPriority) {
                bestCard = card;
                bestTarget = candidateTarget;
                bestPriority = priority;
            }
        }

        if (bestCard == null) {
            return false;
        }

        if (bestCard instanceof PlayerUnitCard) {
            PlayerUnitCard unit = (PlayerUnitCard) bestCard;
            engine.playUnitCard(unit, bestTarget);
            String detail = unit.getName() + " (" + unit.getOverallRating() + " OVR)";
            if (bestTarget != null) {
                detail += " -> " + bestTarget.getDisplayName();
            }
            lastAction = new BotAction(
                    ActionKind.DEPLOY_UNIT, unit, unit, bestTarget,
                    unit.getEffectValue(), 0,
                    "BOT DEPLOYED UNIT", detail);
        } else if (bestCard instanceof TacticSpellCard) {
            TacticSpellCard spell = (TacticSpellCard) bestCard;
            engine.playSpellCard(spell, bestTarget);
            String detail = spell.getName();
            if (bestTarget != null) {
                detail += " -> " + bestTarget.getDisplayName();
            }
            lastAction = new BotAction(
                    ActionKind.CAST_SPELL, spell, null, bestTarget,
                    spell.getEffectValue(), 0,
                    "BOT PLAYED SPELL", detail);
        }
        return true;
    }

    private boolean isBuffEffect(EffectType type)
    {
        return type == EffectType.BUFF_ATTACK
                || type == EffectType.BUFF_STAMINA
                || type == EffectType.BUFF_BOTH;
    }

    private boolean tryUseManagerPower(MatchEngine engine)
    {
        if (engine.isMatchOver()) {
            return false;
        }
        PlayerState active = engine.getMatchState().getActivePlayer();
        PlayerState opponent = engine.getMatchState().getInactivePlayer();
        ManagerCard manager = active.getManager();

        if (!manager.canUsePower(active.getCurrentEnergy())) {
            return false;
        }

        switch (manager.getArchetype()) {
            case TIKI_TAKA -> {
                PlayerUnitCard bestFriendly = findHighestOvrUnit(active.getPitch(), null);
                if (bestFriendly != null) {
                    engine.useManagerPower(bestFriendly);
                    lastAction = new BotAction(
                            ActionKind.MANAGER_POWER, null, null, bestFriendly, 1, 0,
                            "BOT MANAGER: TIKI-TAKA", "+1/+1 to " + bestFriendly.getName());
                    return true;
                }
                return false;
            }
            case GEGENPRESS -> {
                Targetable target = opponent.getGoal();
                for (PlayerUnitCard enemy : opponent.getPitch()) {
                    if (enemy.getCurrentStamina() == 1) {
                        target = enemy;
                        break;
                    }
                }
                engine.useManagerPower(target);
                lastAction = new BotAction(
                        ActionKind.MANAGER_POWER, null, null, target, 1, 0,
                        "BOT MANAGER: GEGENPRESS", "1 damage to " + target.getDisplayName());
                return true;
            }
            case CATENACCIO -> {
                PlayerUnitCard damagedDef = null;
                int maxMissing = 0;
                for (PlayerUnitCard unit : active.getPitch()) {
                    if (unit.getPosition() == Position.DEF) {
                        int missing = unit.getEffectiveMaxStamina() - unit.getCurrentStamina();
                        if (missing > maxMissing) {
                            maxMissing = missing;
                            damagedDef = unit;
                        }
                    }
                }
                Targetable target = (damagedDef != null) ? damagedDef : active.getGoal();
                engine.useManagerPower(target);
                String detail = (damagedDef != null)
                        ? "+2 Stamina to " + damagedDef.getName()
                        : "+2 Keeper Shield to Bot Goal";
                lastAction = new BotAction(
                        ActionKind.MANAGER_POWER, null, null, target, 2, 0,
                        "BOT MANAGER: CATENACCIO", detail);
                return true;
            }
        }
        return false;
    }

    private boolean performOneAttack(MatchEngine engine)
    {
        if (engine.isMatchOver()) {
            return false;
        }
        PlayerState active = engine.getMatchState().getActivePlayer();
        PlayerState opponent = engine.getMatchState().getInactivePlayer();

        // 1. Lethal check on Goal (when unblocked)
        if (!opponent.hasInterceptorOnPitch()) {
            int totalGoalDamage = 0;
            for (PlayerUnitCard unit : active.getPitch()) {
                if (unit.canAttackGoal()) {
                    totalGoalDamage += unit.getGoalAttackDamage();
                }
            }
            int enemyEffectiveHp = opponent.getGoal().getCurrentHp() + opponent.getGoal().getShield();
            if (totalGoalDamage >= enemyEffectiveHp) {
                for (PlayerUnitCard unit : new ArrayList<>(active.getPitch())) {
                    if (unit.canAttackGoal()) {
                        int dmg = unit.getGoalAttackDamage();
                        engine.attackGoal(unit);
                        lastAction = new BotAction(
                                ActionKind.ATTACK_GOAL, null, unit, opponent.getGoal(), dmg, 0,
                                "BOT GOAL SHOT", unit.getName() + " struck your Goal for " + dmg + "!");
                        return true;
                    }
                }
            }
        }

        // 2. Pick the first ready unit that has a smart (non-suicidal) attack
        for (PlayerUnitCard attacker : new ArrayList<>(active.getPitch())) {
            if (!attacker.canAttackUnit()) {
                continue;
            }

            if (opponent.hasInterceptorOnPitch()) {
                PlayerUnitCard interceptor = findBestInterceptor(opponent.getPitch());
                if (interceptor != null) {
                    boolean killsIt = attacker.getEffectiveAttack() >= interceptor.getCurrentStamina();
                    boolean survives = interceptor.getEffectiveAttack() < attacker.getCurrentStamina();
                    // Only crash into an INTERCEPTOR if we kill it, survive, or have teammates ready to follow up
                    if (killsIt || survives || active.getPitch().size() >= 2) {
                        int atkDmg = attacker.getEffectiveAttack();
                        int defDmg = interceptor.getEffectiveAttack();
                        engine.attackUnit(attacker, interceptor);
                        lastAction = new BotAction(
                                ActionKind.ATTACK_UNIT, null, attacker, interceptor, atkDmg, defDmg,
                                "BOT ATTACK", attacker.getName() + " -> " + interceptor.getName());
                        return true;
                    }
                }
                continue;
            }

            PlayerUnitCard favorableTarget = findFavorableTrade(attacker, opponent.getPitch());
            if (favorableTarget != null) {
                int atkDmg = attacker.getEffectiveAttack();
                int defDmg = favorableTarget.getEffectiveAttack();
                engine.attackUnit(attacker, favorableTarget);
                lastAction = new BotAction(
                        ActionKind.ATTACK_UNIT, null, attacker, favorableTarget, atkDmg, defDmg,
                        "BOT ATTACK", attacker.getName() + " -> " + favorableTarget.getName());
                return true;
            }
            if (attacker.canAttackGoal()) {
                int dmg = attacker.getGoalAttackDamage();
                engine.attackGoal(attacker);
                lastAction = new BotAction(
                        ActionKind.ATTACK_GOAL, null, attacker, opponent.getGoal(), dmg, 0,
                        "BOT GOAL SHOT", attacker.getName() + " struck your Goal for " + dmg + "!");
                return true;
            }

            // QUICK_COUNTER on deploy turn: ONLY chip-attack if the attacker survives cleanly!
            // Never suicide a brand-new unit into a bigger defender—keep it on pitch for Chemistry & next turn!
            PlayerUnitCard safeChipTarget = findSafeChipTarget(attacker, opponent.getPitch());
            if (safeChipTarget != null) {
                int atkDmg = attacker.getEffectiveAttack();
                int defDmg = safeChipTarget.getEffectiveAttack();
                engine.attackUnit(attacker, safeChipTarget);
                lastAction = new BotAction(
                        ActionKind.ATTACK_UNIT, null, attacker, safeChipTarget, atkDmg, defDmg,
                        "BOT ATTACK", attacker.getName() + " -> " + safeChipTarget.getName());
                return true;
            }
        }
        return false;
    }

    private PlayerUnitCard findSafeChipTarget(PlayerUnitCard attacker, List<PlayerUnitCard> enemyPitch)
    {
        PlayerUnitCard best = null;
        for (PlayerUnitCard enemy : enemyPitch) {
            if (enemy.getEffectiveAttack() < attacker.getCurrentStamina()) {
                if (best == null || enemy.getOverallRating() > best.getOverallRating()) {
                    best = enemy;
                }
            }
        }
        return best;
    }

    private PlayerUnitCard findBestInterceptor(List<PlayerUnitCard> enemyPitch)
    {
        PlayerUnitCard best = null;
        for (PlayerUnitCard enemy : enemyPitch) {
            if (!enemy.hasKeyword(Keyword.INTERCEPTOR)) {
                continue;
            }
            if (best == null || enemy.getCurrentStamina() < best.getCurrentStamina()) {
                best = enemy;
            }
        }
        return best;
    }

    private PlayerUnitCard findFavorableTrade(PlayerUnitCard attacker, List<PlayerUnitCard> enemyPitch)
    {
        PlayerUnitCard best = null;
        for (PlayerUnitCard enemy : enemyPitch) {
            boolean killsEnemy = attacker.getEffectiveAttack() >= enemy.getCurrentStamina();
            boolean survives = enemy.getEffectiveAttack() < attacker.getCurrentStamina();
            boolean tradesUp = enemy.getOverallRating() >= attacker.getOverallRating();
            if (killsEnemy && (survives || tradesUp)) {
                if (best == null || enemy.getOverallRating() > best.getOverallRating()) {
                    best = enemy;
                }
            }
        }
        return best;
    }
}
