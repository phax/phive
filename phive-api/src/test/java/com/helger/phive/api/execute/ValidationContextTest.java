/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phive.api.execute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.time.Clock;
import java.util.Locale;

import org.junit.Test;

import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.phive.api.validity.IValidityDeterminator;

/**
 * Test class for class {@link ValidationContext}.
 *
 * @author Philip Helger
 */
public final class ValidationContextTest
{
  @Test
  public void testBasic ()
  {
    final ValidationContext aCtx = ValidationContext.createDefault ();
    assertNull (aCtx.locale ());
    assertNull (aCtx.clock ());
    assertNotNull (aCtx.validityDeterminator ());

    final Clock aClock = Clock.systemUTC ();
    final IValidityDeterminator aVD = (x, y) -> EExtendedValidity.UNCLEAR;
    final ValidationContext aCtx2 = aCtx.withLocale (Locale.GERMAN).withClock (aClock).withValidityDeterminator (aVD);
    assertEquals (Locale.GERMAN, aCtx2.locale ());
    assertSame (aClock, aCtx2.clock ());
    assertSame (aVD, aCtx2.validityDeterminator ());
    // The original is unchanged
    assertNull (aCtx.locale ());

    assertEquals (Locale.US, ValidationContext.createDefault (Locale.US).locale ());
    assertEquals (new ValidationContext (Locale.US, aClock, aVD), new ValidationContext (Locale.US, aClock, aVD));
  }

  @Test (expected = NullPointerException.class)
  public void testNoValidityDeterminator ()
  {
    new ValidationContext (null, null, null);
  }
}
