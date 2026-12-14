/*
 * Copyright (C) 2026 Odba
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.odba.lazyballer.core.ad;

import com.odba.lazyballer.config.LazyBallerConfig;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AdTemplateEngineTest {

    @Test
    void formatsAllPlaceholdersUsingLoggedInIgnByDefault() {
        LazyBallerConfig config = new LazyBallerConfig();
        config.adBudget = " 750m ";
        config.adIgnOverride = "   ";
        config.adMin = "10m";
        config.adMax = "600m";
        config.adRules = "no skins/dyes";

        String formatted = AdTemplateEngine.formatTemplate(
                "Lowballing {budget}/{purse} ({min}-{max}) {rules} /visit {ign} | /visit me | {unknown}",
                config,
                " Notched "
        );

        assertEquals(
                "Lowballing 750m/750m (10m-600m) no skins/dyes /visit Notched | /visit me | {unknown}",
                formatted
        );
    }

    @Test
    void formatsIgnUsingOverrideWhenPresent() {
        LazyBallerConfig config = new LazyBallerConfig();
        config.adIgnOverride = " AltLowballer ";

        String formatted = AdTemplateEngine.formatTemplate("Lowballing! /visit {ign}", config, "MainAccount");

        assertEquals("Lowballing! /visit AltLowballer", formatted);
    }

    @Test
    void formatsNullTemplateAndNullFieldsSafely() {
        assertEquals("", AdTemplateEngine.formatTemplate(null, new LazyBallerConfig(), "Player"));

        LazyBallerConfig config = new LazyBallerConfig();
        config.adBudget = null;
        config.adIgnOverride = null;
        config.adMin = null;
        config.adMax = null;
        config.adRules = null;

        assertEquals(
                "b= p= min= max= r= ign=",
                AdTemplateEngine.formatTemplate("b={budget} p={purse} min={min} max={max} r={rules} ign={ign}", config, "  ")
        );
        assertEquals("visit Player", AdTemplateEngine.formatTemplate("visit {ign}", null, "Player"));
    }

    @Test
    void rotatesAcrossThreeTemplatesAndWrapsAround() {
        AtomicLong now = new AtomicLong(0L);
        AdTemplateEngine engine = new AdTemplateEngine(now::get);
        LazyBallerConfig config = new LazyBallerConfig();
        config.adCooldownSeconds = 0;
        config.adTemplates = List.of("Ad 1 {ign}", "Ad 2 {ign}", "Ad 3 {ign}");

        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.READY, "Ad 1 Steve", 0),
                engine.nextAd(config, "Steve"));
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.READY, "Ad 2 Steve", 0),
                engine.nextAd(config, "Steve"));
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.READY, "Ad 3 Steve", 0),
                engine.nextAd(config, "Steve"));
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.READY, "Ad 1 Steve", 0),
                engine.nextAd(config, "Steve"));
    }

    @Test
    void avoidsDuplicateRenderedOutputWhenTwoTemplatesRenderIdenticallyAndThirdDiffers() {
        AtomicLong now = new AtomicLong(0L);
        AdTemplateEngine engine = new AdTemplateEngine(now::get);
        LazyBallerConfig config = new LazyBallerConfig();
        config.adCooldownSeconds = 0;
        config.adBudget = "500m";
        config.adTemplates = List.of(
                "Buying {budget}!",
                "Buying {purse}!",
                "/visit {ign} buying {budget}"
        );

        AdTemplateEngine.AdResult first = engine.nextAd(config, "Alex");
        assertEquals(AdTemplateEngine.Status.READY, first.status());
        assertEquals("Buying 500m!", first.message());

        AdTemplateEngine.AdResult second = engine.nextAd(config, "Alex");
        assertEquals(AdTemplateEngine.Status.READY, second.status());
        assertEquals("buying 500m | /visit Alex", second.message());

        AdTemplateEngine.AdResult third = engine.nextAd(config, "Alex");
        assertEquals(AdTemplateEngine.Status.READY, third.status());
        assertEquals("Buying 500m!", third.message());
    }

    @Test
    void advancesRotationEvenWhenAllTemplatesRenderIdentically() {
        AtomicLong now = new AtomicLong(0L);
        AdTemplateEngine engine = new AdTemplateEngine(now::get);
        LazyBallerConfig config = new LazyBallerConfig();
        config.adCooldownSeconds = 0;
        config.adBudget = "500m";
        config.adTemplates = List.of("Same {budget}", "Same {purse}");

        assertEquals("Same 500m", engine.nextAd(config, "Alex").message());
        assertEquals("Same 500m", engine.nextAd(config, "Alex").message());

        config.adTemplates = List.of("First", "Second");
        assertEquals("First", engine.nextAd(config, "Alex").message());
    }

    @Test
    void enforcesCooldownWithRoundedUpRemainingSecondsAndZeroCooldownImmediateCalls() {
        AtomicLong now = new AtomicLong(0L);
        AdTemplateEngine engine = new AdTemplateEngine(now::get);
        LazyBallerConfig config = new LazyBallerConfig();
        config.adCooldownSeconds = 15;
        config.adTemplates = List.of("First", "Second");

        AdTemplateEngine.AdResult initial = engine.nextAd(config, "Steve");
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.READY, "First", 0), initial);

        now.set(5_000L);
        AdTemplateEngine.AdResult atFiveSeconds = engine.nextAd(config, "Steve");
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.ON_COOLDOWN, "", 10), atFiveSeconds);

        now.set(5_001L);
        AdTemplateEngine.AdResult atFiveSecondsPlusOneMs = engine.nextAd(config, "Steve");
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.ON_COOLDOWN, "", 10), atFiveSecondsPlusOneMs);

        now.set(15_000L);
        AdTemplateEngine.AdResult atFifteenSeconds = engine.nextAd(config, "Steve");
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.READY, "Second", 0), atFifteenSeconds);

        config.adCooldownSeconds = 0;
        AdTemplateEngine.AdResult immediate = engine.nextAd(config, "Steve");
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.READY, "First", 0), immediate);
    }

    @Test
    void noTemplatesDoesNotStartCooldownAndResetClearsState() {
        AtomicLong now = new AtomicLong(0L);
        AdTemplateEngine engine = new AdTemplateEngine(now::get);

        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.NO_TEMPLATES, "", 0),
                engine.nextAd(null, "Steve"));

        LazyBallerConfig config = new LazyBallerConfig();
        config.adCooldownSeconds = 15;
        config.adTemplates = Arrays.asList(null, "", "   ");
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.NO_TEMPLATES, "", 0),
                engine.nextAd(config, "Steve"));

        config.adTemplates = List.of("Alpha", "Beta");
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.READY, "Alpha", 0),
                engine.nextAd(config, "Steve"));

        now.set(1_000L);
        assertEquals(AdTemplateEngine.Status.ON_COOLDOWN, engine.nextAd(config, "Steve").status());

        engine.reset();
        AdTemplateEngine.AdResult afterReset = engine.nextAd(config, "Steve");
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.READY, "Alpha", 0), afterReset);
    }

    @Test
    void handlesDefaultAndNullClockConstructorsNullTemplateListAndNegativeCooldown() {
        AdTemplateEngine defaultClockEngine = new AdTemplateEngine();
        AdTemplateEngine nullClockEngine = new AdTemplateEngine(null);

        LazyBallerConfig nullListConfig = new LazyBallerConfig();
        nullListConfig.adTemplates = null;
        assertEquals(new AdTemplateEngine.AdResult(AdTemplateEngine.Status.NO_TEMPLATES, "", 0),
                defaultClockEngine.nextAd(nullListConfig, "Steve"));

        LazyBallerConfig negativeCooldownConfig = new LazyBallerConfig();
        negativeCooldownConfig.adCooldownSeconds = -5;
        negativeCooldownConfig.adTemplates = List.of("One", "Two");

        assertEquals("One", nullClockEngine.nextAd(negativeCooldownConfig, "Steve").message());
        assertEquals("Two", nullClockEngine.nextAd(negativeCooldownConfig, "Steve").message());
    }

    @Test
    void rewritesVisitLeadingSlashTemplatesSoOutputNeverStartsWithSlash() {
        LazyBallerConfig config = new LazyBallerConfig();
        config.adBudget = "500m";
        config.adMin = "5m";
        config.adRules = "no skins/dyes";
        config.adCooldownSeconds = 0;

        String visitMeFormatted = AdTemplateEngine.formatTemplate(
                "/visit me Lowballing with {budget}! Min {min}, {rules}",
                config,
                "Steve"
        );
        assertFalse(visitMeFormatted.startsWith("/"));
        assertEquals("Lowballing with 500m! Min 5m, no skins/dyes | /visit me", visitMeFormatted);

        String visitIgnFormatted = AdTemplateEngine.formatTemplate(
                "  /visit {ign} Buying items!  ",
                config,
                "Steve"
        );
        assertFalse(visitIgnFormatted.startsWith("/"));
        assertEquals("Buying items! | /visit Steve", visitIgnFormatted);

        String uppercaseVisit = AdTemplateEngine.formatTemplate(
                "/VISIT Alex Buying hyperion",
                config,
                "Steve"
        );
        assertFalse(uppercaseVisit.startsWith("/"));
        assertEquals("Buying hyperion | /VISIT Alex", uppercaseVisit);

        AdTemplateEngine engine = new AdTemplateEngine(() -> 0L);
        config.adTemplates = List.of("/visit me Lowballing with {budget}!");
        AdTemplateEngine.AdResult result = engine.nextAd(config, "Steve");
        assertEquals(AdTemplateEngine.Status.READY, result.status());
        assertFalse(result.message().startsWith("/"));
        assertEquals("Lowballing with 500m! | /visit me", result.message());
    }

    @Test
    void stripsArbitraryLeadingSlashesAndTrimsFormattedMessages() {
        LazyBallerConfig config = new LazyBallerConfig();

        assertEquals("say Hello world", AdTemplateEngine.formatTemplate("/say Hello world", config, "Steve"));
        assertEquals("msg Steve hi", AdTemplateEngine.formatTemplate("///msg {ign} hi", config, "Steve"));
        assertEquals("visit Steve", AdTemplateEngine.formatTemplate("/visit {ign}", config, "Steve"));
        assertEquals("", AdTemplateEngine.formatTemplate("   /   ", config, "Steve"));
        assertEquals("foo", AdTemplateEngine.formatTemplate("/ / foo", config, "Steve"));
        assertEquals("", AdTemplateEngine.preventLeadingSlash(null));
        assertEquals(
                "Lowballing 500m | /visit Steve",
                AdTemplateEngine.preventLeadingSlash("  Lowballing 500m | /visit Steve  ")
        );
    }
}
