/*
 * Copyright (C) 2023-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.ves.model.v1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

import com.helger.datetime.xml.XMLOffsetDateTime;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.phive.api.executorset.status.EValidationExecutorStatusType;
import com.helger.phive.api.executorset.status.IValidationExecutorSetStatus;
import com.helger.phive.ves.v10.VesStatusHistoryItemType;
import com.helger.phive.ves.v10.VesStatusHistoryType;
import com.helger.phive.ves.v10.VesStatusReplacementType;
import com.helger.phive.ves.v10.VesStatusType;

/**
 * Test class for class {@link VESStatus1Helper}.
 *
 * @author Philip Helger
 */
public final class VESStatus1HelperTest
{
  @NonNull
  private static VesStatusType _createStatus (@Nullable final String sReplacementClassifier)
  {
    final VesStatusType ret = new VesStatusType ();
    ret.setGroupId ("com.helger.phive.test");
    ret.setArtifactId ("old");
    ret.setVersion ("1.0");
    ret.setStatusLastModified (XMLOffsetDateTime.now ());
    ret.setDeprecated (Boolean.TRUE);

    final VesStatusReplacementType aReplacement = new VesStatusReplacementType ();
    aReplacement.setGroupId ("com.helger.phive.test");
    aReplacement.setArtifactId ("new");
    aReplacement.setVersion ("2.0");
    aReplacement.setClassifier (sReplacementClassifier);
    ret.setReplacement (aReplacement);

    final VesStatusHistoryItemType aHI = new VesStatusHistoryItemType ();
    aHI.setChangeDateTime (XMLOffsetDateTime.now ());
    aHI.setAuthor ("test");
    aHI.setChangeCode ("deprecate");
    aHI.setValue ("Deprecated");
    final VesStatusHistoryType aHistory = new VesStatusHistoryType ();
    aHistory.addHistoryItem (aHI);
    ret.setHistory (aHistory);
    return ret;
  }

  @Test
  public void testReplacementWithClassifier ()
  {
    final IValidationExecutorSetStatus aStatus = VESStatus1Helper.convert (_createStatus ("special"));
    final DVRCoordinate aReplacement = aStatus.getReplacementVESID ();
    assertNotNull (aReplacement);
    assertEquals ("com.helger.phive.test:new:2:special", aReplacement.getAsSingleID ());
    assertEquals ("special", aReplacement.getClassifier ());
  }

  @Test
  public void testReplacementWithoutClassifier ()
  {
    final IValidationExecutorSetStatus aStatus = VESStatus1Helper.convert (_createStatus (null));
    final DVRCoordinate aReplacement = aStatus.getReplacementVESID ();
    assertNotNull (aReplacement);
    assertEquals ("com.helger.phive.test:new:2", aReplacement.getAsSingleID ());
    assertNull (aReplacement.getClassifier ());
  }

  @Test
  public void testReplacementInvalidVersion ()
  {
    final VesStatusType aSrc = _createStatus (null);
    aSrc.getReplacement ().setVersion ("1 0");

    final ErrorList aErrorList = new ErrorList ();
    final IValidationExecutorSetStatus aStatus = VESStatus1Helper.convert (aSrc, aErrorList);
    assertNotNull (aStatus);
    assertNull (aStatus.getReplacementVESID ());
    assertEquals (aErrorList.toString (), 1, aErrorList.size ());
    assertTrue (aErrorList.toString (),
                aErrorList.toString ().contains ("The replacement VESID 'com.helger.phive.test:new:1 0' is invalid"));

    // The rest of the status is still converted
    assertTrue (aStatus.isDeprecated ());
    assertEquals (1, aStatus.getAllHistoryItems ().size ());

    // Without error list it is only logged
    assertNull (VESStatus1Helper.convert (aSrc).getReplacementVESID ());
  }

  @Test
  public void testReplacementInvalidClassifier ()
  {
    // Previously an uncaught IllegalArgumentException
    final ErrorList aErrorList = new ErrorList ();
    final IValidationExecutorSetStatus aStatus = VESStatus1Helper.convert (_createStatus ("a b"), aErrorList);
    assertNull (aStatus.getReplacementVESID ());
    assertTrue (aErrorList.toString (),
                aErrorList.toString ()
                          .contains ("The replacement VESID 'com.helger.phive.test:new:2.0:a b' is invalid"));

    assertNull (VESStatus1Helper.convert (_createStatus ("a b")).getReplacementVESID ());
  }

  @Test
  public void testReplacementValidNoError ()
  {
    final ErrorList aErrorList = new ErrorList ();
    assertNotNull (VESStatus1Helper.convert (_createStatus ("special"), aErrorList).getReplacementVESID ());
    assertTrue (aErrorList.toString (), aErrorList.isEmpty ());
  }

  @Test
  public void testDeprecatedAndExpired ()
  {
    // Previously the deprecated flag was lost, because the status type was EXPIRED
    final VesStatusType aSrc = _createStatus (null);
    aSrc.setValidTo (XMLOffsetDateTime.now ().minusDays (1));

    final IValidationExecutorSetStatus aStatus = VESStatus1Helper.convert (aSrc);
    assertTrue (aStatus.isDeprecated ());
    assertSame (EValidationExecutorStatusType.EXPIRED, aStatus.getType ());
    assertSame (EValidationExecutorStatusType.DEPRECATED, aStatus.getTypePer (aStatus.getValidTo ().minusDays (1)));
    assertFalse (aStatus.isActivePer (aStatus.getValidTo ().minusDays (1)));
  }
}
