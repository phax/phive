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
package com.helger.phive.result.json;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.datetime.web.PDTWebDateHelper;
import com.helger.json.IJsonArray;
import com.helger.json.IJsonObject;
import com.helger.json.JsonArray;
import com.helger.json.JsonObject;
import com.helger.phive.result.CPhiveResult;
import com.helger.phive.result.PhiveResultHelper;
import com.helger.phive.result.model.PhiveResult;
import com.helger.phive.result.model.PhiveResultItem;
import com.helger.phive.result.model.PhiveResultLayer;

/**
 * Write a {@link PhiveResult} as JSON in the layout of format version 1.0
 * ({@link CPhiveResult#FORMAT_VERSION_V1}), as created by phive before v13.0.0. Compared to format
 * version 2.0 ({@link PhiveJsonCodec}):
 * <ul>
 * <li>there is no <code>formatVersion</code>, no overall <code>validity</code> and no
 * <code>sourceDocument</code></li>
 * <li>each layer additionally contains the tri-state <code>success</code> (see
 * {@link PhiveResultHelper#getV1SuccessValue(com.helger.phive.api.validity.EExtendedValidity)})</li>
 * <li>the error location of an item is called {@link CPhiveResult#V1_ERROR_LOCATION}</li>
 * </ul>
 * All other fields are identical. Reading is done with {@link PhiveJsonCodec#read(IJsonObject)},
 * which also understands format version 1.0.
 *
 * @author Philip Helger
 * @since 13.0.2
 */
@Immutable
public final class PhiveJsonCodecV1
{
  private PhiveJsonCodecV1 ()
  {}

  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResultItem aItem)
  {
    ValueEnforcer.notNull (aItem, "Item");
    return new JsonObject ().addIfNotNull (CPhiveResult.ERROR_DATETIME,
                                           aItem.errorDateTime () == null ? null
                                                                          : PDTWebDateHelper.getAsStringXSD (aItem.errorDateTime ()))
                            .addIfNotNull (CPhiveResult.ERROR_LEVEL, aItem.errorLevel ())
                            .addIfNotNull (CPhiveResult.ERROR_ID, aItem.errorID ())
                            .addIfNotNull (CPhiveResult.ERROR_FIELD_NAME, aItem.errorFieldName ())
                            .addIfNotNull (CPhiveResult.V1_ERROR_LOCATION,
                                           PhiveJsonCodec.getAsJson (aItem.errorLocation ()))
                            .addIfNotNull (CPhiveResult.TEST, aItem.test ())
                            .addIfNotNull (CPhiveResult.ERROR_TEXT, aItem.errorText ())
                            .addIfNotNull (CPhiveResult.EXCEPTION, PhiveJsonCodec.getAsJson (aItem.exception ()));
  }

  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResultLayer aLayer)
  {
    ValueEnforcer.notNull (aLayer, "Layer");
    final IJsonArray aItems = new JsonArray ();
    for (final PhiveResultItem aItem : aLayer.items ())
      aItems.add (getAsJson (aItem));
    return new JsonObject ().add (CPhiveResult.SUCCESS, PhiveResultHelper.getV1SuccessValue (aLayer.validity ()))
                            .add (CPhiveResult.VALIDITY, aLayer.validity ().getID ())
                            .add (CPhiveResult.ARTIFACT_TYPE, aLayer.artifactType ())
                            .addIfNotNull (CPhiveResult.ARTIFACT_PATH_TYPE, aLayer.artifactPathType ())
                            .add (CPhiveResult.ARTIFACT_PATH, aLayer.artifactPath ())
                            .add (CPhiveResult.ITEMS, aItems)
                            .add (CPhiveResult.DURATION_MS, aLayer.durationMS ());
  }

  /**
   * Add all fields of the result in the layout of format version 1.0 to the provided JSON object.
   * The source document of the result is not written, because format version 1.0 does not know it.
   *
   * @param aTarget
   *        The JSON object to add to. May not be <code>null</code>.
   * @param aResult
   *        The result to add. May not be <code>null</code>.
   */
  public static void applyTo (@NonNull final IJsonObject aTarget, @NonNull final PhiveResult aResult)
  {
    ValueEnforcer.notNull (aTarget, "Target");
    ValueEnforcer.notNull (aResult, "Result");

    final IJsonArray aResults = new JsonArray ();
    for (final PhiveResultLayer aLayer : aResult.results ())
      aResults.add (getAsJson (aLayer));

    if (aResult.validationDateTime () != null)
      aTarget.add (CPhiveResult.VALIDATION_DATETIME, PDTWebDateHelper.getAsStringXSD (aResult.validationDateTime ()));
    if (aResult.validationSource () != null)
      aTarget.add (CPhiveResult.VALIDATION_SOURCE, PhiveJsonCodec.getAsJson (aResult.validationSource ()));
    if (aResult.ves () != null)
      aTarget.add (CPhiveResult.VES, PhiveJsonCodec.getAsJson (aResult.ves ()));
    aTarget.add (CPhiveResult.SUCCESS, aResult.success ());
    aTarget.add (CPhiveResult.INTERRUPTED, aResult.interrupted ());
    aTarget.addIfNotNull (CPhiveResult.MOST_SEVERE_ERROR_LEVEL, aResult.mostSevereErrorLevel ());
    aTarget.add (CPhiveResult.RESULTS, aResults);
    aTarget.addIfNotNull (CPhiveResult.DURATION_MS, aResult.durationMS ());
  }

  /**
   * @param aResult
   *        The result to convert. May not be <code>null</code>.
   * @return A new JSON object in the layout of format version 1.0. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResult aResult)
  {
    final IJsonObject ret = new JsonObject ();
    applyTo (ret, aResult);
    return ret;
  }
}
