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

/**
 * レベルに必要なEXPの計算式「squareCoefficient × レベル² + linearCoefficient × レベル」。
 * 必要なEXPは、前のレベルからの差ではなく、参加してからの合計。
 */
public record LevelFormula(int squareCoefficient, int linearCoefficient)
{
    public final static int MAX_COEFFICIENT = 10_000;
    /** 最初の数レベルはすぐに上がり、その後はゆっくり上がる値（レベル5で250、レベル10で1,000） */
    public final static LevelFormula DEFAULT = new LevelFormula(10, 0);
    
    /**
     * @return レベルが1つ上がるごとに必要なEXPが増える式ならtrue。両方が0だと、何レベルでも0になる
     */
    public boolean isUsable()
    {
        return isCoefficient(squareCoefficient) && isCoefficient(linearCoefficient) && squareCoefficient + linearCoefficient > 0;
    }
    
    private static boolean isCoefficient(int value)
    {
        return value >= 0 && value <= MAX_COEFFICIENT;
    }
    
    public long requiredExp(int level)
    {
        return (long)squareCoefficient * level * level + (long)linearCoefficient * level;
    }
    
    /**
     * @return そのEXPで届いているレベル。レベル1に届いていなければ0
     */
    public int levelOf(long exp)
    {
        int level = (int)estimateLevel(exp);
        // 平方根の丸めで1つずれることがあるので、式に当てはめて合わせる
        while(requiredExp(level) > exp)
            level--;
        while(requiredExp(level + 1) <= exp)
            level++;
        return level;
    }
    
    /** requiredExp(level) = exp を、level について解く */
    private double estimateLevel(long exp)
    {
        if(squareCoefficient == 0)
            return (double)exp / linearCoefficient;
        double linear = linearCoefficient;
        return (Math.sqrt(linear * linear + 4.0 * squareCoefficient * exp) - linear) / (2.0 * squareCoefficient);
    }
}
