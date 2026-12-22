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
package com.jagrosh.vortex.automod;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class LinkExtractorTest
{
    private final static String LINK = "https://bit.ly/abc";
    
    @Test
    public void decorationAndPunctuationAroundLinksIsRemoved()
    {
        for(String text: List.of(LINK, "[ここ](" + LINK + ")", "[ここ](<" + LINK + ">)", "<" + LINK + ">", "||" + LINK + "||", 
                "**" + LINK + "**", "__" + LINK + "__", "~~" + LINK + "~~", "（" + LINK + "）", "見て " + LINK + "。", LINK + ", ok?", "\"" + LINK + "\""))
            assertEquals(text, List.of(LINK), LinkExtractor.linksIn(text));
    }
    
    @Test
    public void linkIsFoundBeforeAMessageLongRunOfMarks()
    {
        // Discordの投稿は最長4000文字
        for(String mark: List.of("!", "。", "**", "__", "~~"))
            assertEquals(mark, List.of(LINK), LinkExtractor.linksIn(LINK + mark.repeat(2000)));
    }
    
    @Test
    public void balancedParenthesesAndSymbolsInsideLinksAreKept()
    {
        String article = "https://ja.wikipedia.org/wiki/Vortex_(曖昧さ回避)";
        assertEquals(List.of(article), LinkExtractor.linksIn("[記事](" + article + ")"));
        String slug = "https://example.com/a_b-c/?x=1&y=*z#top_";
        assertEquals(List.of(slug), LinkExtractor.linksIn(slug));
    }
    
    @Test
    public void adjacentLinksAreFoundInOrderWithoutDuplicates()
    {
        assertEquals(List.of("https://a.example/1", "HTTP://b.example/2"), 
                LinkExtractor.linksIn("[1](https://a.example/1)[2](HTTP://b.example/2) https://a.example/1"));
        assertEquals(List.of("https://a.example/1", "https://b.example/2"), LinkExtractor.linksIn("[1](https://a.example/1)https://b.example/2"));
    }
    
    @Test
    public void textWithoutLinksHasNoLinks()
    {
        assertEquals(List.of(), LinkExtractor.linksIn("bit.ly/abc と http:// だけ"));
    }
}
