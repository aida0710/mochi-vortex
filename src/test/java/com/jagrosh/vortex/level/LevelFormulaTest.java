/*
 * Copyright 2026 Masaki Aida.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.jagrosh.vortex.level;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class LevelFormulaTest
{
    @Test
    public void requiredExpIsTheSumOfTheTwoTerms()
    {
        assertEquals(1_000, LevelFormula.DEFAULT.requiredExp(10));
        assertEquals(375, new LevelFormula(5, 50).requiredExp(5));
    }
    
    @Test
    public void levelRisesExactlyWhenTheRequiredExpIsReached()
    {
        int max = LevelFormula.MAX_COEFFICIENT;
        List<LevelFormula> formulas = List.of(LevelFormula.DEFAULT, new LevelFormula(5, 50), new LevelFormula(0, 100), 
                new LevelFormula(1, 0), new LevelFormula(0, 1), new LevelFormula(max, max));
        for(LevelFormula formula: formulas)
            for(int level = 1; level <= LevelReward.MAX_LEVEL; level++)
            {
                long required = formula.requiredExp(level);
                assertEquals(formula + " at " + required, level, formula.levelOf(required));
                assertEquals(formula + " before " + required, level - 1, formula.levelOf(required - 1));
            }
    }
    
    @Test
    public void formulaThatNeverRequiresMoreExpIsNotUsable()
    {
        assertTrue(new LevelFormula(0, 1).isUsable());
        assertFalse(new LevelFormula(0, 0).isUsable());
        assertFalse(new LevelFormula(10, -1).isUsable());
        assertFalse(new LevelFormula(LevelFormula.MAX_COEFFICIENT + 1, 0).isUsable());
    }
}
