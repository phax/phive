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
package com.helger.phive.result.xml;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.datetime.web.PDTWebDateHelper;
import com.helger.phive.result.CPhiveResult;
import com.helger.phive.result.PhiveResultHelper;
import com.helger.phive.result.model.PhiveResult;
import com.helger.phive.result.model.PhiveResultException;
import com.helger.phive.result.model.PhiveResultItem;
import com.helger.phive.result.model.PhiveResultLayer;
import com.helger.phive.result.model.PhiveResultLocation;
import com.helger.phive.result.model.PhiveResultSource;
import com.helger.phive.result.model.PhiveResultVES;
import com.helger.phive.result.model.PhiveResultVESStatus;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.MicroElement;

/**
 * Write a {@link PhiveResult} as XML in the layout of format version 1.0
 * ({@link CPhiveResult#FORMAT_VERSION_V1}), as created by phive before v13.0.0. Compared to format
 * version 2.0 ({@link PhiveXMLCodec}):
 * <ul>
 * <li>all elements are in no namespace and there is no XML Schema</li>
 * <li>there is no <code>formatVersion</code>, no overall <code>validity</code> and no
 * <code>sourceDocument</code></li>
 * <li>each layer additionally contains the tri-state <code>success</code> (see
 * {@link PhiveResultHelper#getV1SuccessValue(com.helger.phive.api.validity.EExtendedValidity)})</li>
 * <li>the error location of an item is called {@link CPhiveResult#V1_ERROR_LOCATION}</li>
 * </ul>
 * All other elements are identical. Reading is done with {@link PhiveXMLCodec#read(IMicroElement)},
 * which also understands format version 1.0.
 *
 * @author Philip Helger
 * @since 13.0.2
 */
@Immutable
public final class PhiveXMLCodecV1
{
  private PhiveXMLCodecV1 ()
  {}

  private static void _addIfNotNull (@NonNull final IMicroElement aParent,
                                     @NonNull final String sName,
                                     @Nullable final Object aValue)
  {
    if (aValue != null)
      aParent.addElement (sName).addText (String.valueOf (aValue));
  }

  private static void _addIfNotNull (@NonNull final IMicroElement aParent, @Nullable final IMicroElement aChild)
  {
    if (aChild != null)
      aParent.addChild (aChild);
  }

  @Nullable
  public static IMicroElement getAsXML (@Nullable final PhiveResultLocation aLocation,
                                        @NonNull @Nonempty final String sElementName)
  {
    if (aLocation == null)
      return null;
    final IMicroElement ret = new MicroElement (sElementName);
    _addIfNotNull (ret, CPhiveResult.RESOURCE_ID, aLocation.resourceID ());
    _addIfNotNull (ret, CPhiveResult.LINE_NUM, aLocation.lineNumber ());
    _addIfNotNull (ret, CPhiveResult.COLUMN_NUM, aLocation.columnNumber ());
    return ret;
  }

  @Nullable
  public static IMicroElement getAsXML (@Nullable final PhiveResultException aException,
                                        @NonNull @Nonempty final String sElementName)
  {
    if (aException == null)
      return null;
    final IMicroElement ret = new MicroElement (sElementName);
    _addIfNotNull (ret, CPhiveResult.EXCEPTION_CLASS, aException.className ());
    _addIfNotNull (ret, CPhiveResult.EXCEPTION_MESSAGE, aException.message ());
    _addIfNotNull (ret, CPhiveResult.EXCEPTION_STACK_TRACE, aException.stackTrace ());
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultItem aItem,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aItem, "Item");
    final IMicroElement ret = new MicroElement (sElementName);
    _addIfNotNull (ret,
                   CPhiveResult.ERROR_DATETIME,
                   aItem.errorDateTime () == null ? null : PDTWebDateHelper.getAsStringXSD (aItem.errorDateTime ()));
    _addIfNotNull (ret, CPhiveResult.ERROR_LEVEL, aItem.errorLevel ());
    _addIfNotNull (ret, CPhiveResult.ERROR_ID, aItem.errorID ());
    _addIfNotNull (ret, CPhiveResult.ERROR_FIELD_NAME, aItem.errorFieldName ());
    _addIfNotNull (ret, getAsXML (aItem.errorLocation (), CPhiveResult.V1_ERROR_LOCATION));
    _addIfNotNull (ret, CPhiveResult.TEST, aItem.test ());
    _addIfNotNull (ret, CPhiveResult.ERROR_TEXT, aItem.errorText ());
    _addIfNotNull (ret, getAsXML (aItem.exception (), CPhiveResult.EXCEPTION));
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultSource aSource,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aSource, "Source");
    final IMicroElement ret = new MicroElement (sElementName);
    _addIfNotNull (ret, CPhiveResult.SOURCE_TYPE_ID, aSource.sourceTypeID ());
    _addIfNotNull (ret, CPhiveResult.SYSTEM_ID, aSource.systemID ());
    _addIfNotNull (ret, CPhiveResult.PARTIAL_SOURCE, Boolean.valueOf (aSource.partialSource ()));
    _addIfNotNull (ret, CPhiveResult.PAYLOAD_BASE64, aSource.payloadBase64 ());
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultVESStatus aStatus,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aStatus, "Status");
    final IMicroElement ret = new MicroElement (sElementName);
    _addIfNotNull (ret,
                   CPhiveResult.STATUS_LAST_MODIFICATION,
                   PDTWebDateHelper.getAsStringXSD (aStatus.lastModification ()));
    _addIfNotNull (ret, CPhiveResult.STATUS_TYPE, aStatus.type ());
    _addIfNotNull (ret,
                   CPhiveResult.STATUS_VALID_FROM,
                   aStatus.validFrom () == null ? null : PDTWebDateHelper.getAsStringXSD (aStatus.validFrom ()));
    _addIfNotNull (ret,
                   CPhiveResult.STATUS_VALID_TO,
                   aStatus.validTo () == null ? null : PDTWebDateHelper.getAsStringXSD (aStatus.validTo ()));
    if (StringHelper.isNotEmpty (aStatus.deprecationReason ()))
      _addIfNotNull (ret, CPhiveResult.STATUS_DEPRECATION_REASON, aStatus.deprecationReason ());
    _addIfNotNull (ret, CPhiveResult.STATUS_REPLACEMENT_VESID, aStatus.replacementVESID ());
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultVES aVES,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aVES, "VES");
    final IMicroElement ret = new MicroElement (sElementName);
    _addIfNotNull (ret, CPhiveResult.VESID, aVES.vesID ());
    _addIfNotNull (ret, CPhiveResult.NAME, aVES.name ());
    _addIfNotNull (ret, CPhiveResult.DEPRECATED, Boolean.valueOf (aVES.deprecated ()));
    ret.addChild (getAsXML (aVES.status (), CPhiveResult.STATUS));
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultLayer aLayer,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aLayer, "Layer");
    final IMicroElement ret = new MicroElement (sElementName);
    _addIfNotNull (ret, CPhiveResult.SUCCESS, PhiveResultHelper.getV1SuccessValue (aLayer.validity ()));
    _addIfNotNull (ret, CPhiveResult.VALIDITY, aLayer.validity ().getID ());
    _addIfNotNull (ret, CPhiveResult.ARTIFACT_TYPE, aLayer.artifactType ());
    _addIfNotNull (ret, CPhiveResult.ARTIFACT_PATH_TYPE, aLayer.artifactPathType ());
    _addIfNotNull (ret, CPhiveResult.ARTIFACT_PATH, aLayer.artifactPath ());
    for (final PhiveResultItem aItem : aLayer.items ())
      ret.addChild (getAsXML (aItem, CPhiveResult.XML_ITEM));
    _addIfNotNull (ret, CPhiveResult.DURATION_MS, Long.valueOf (aLayer.durationMS ()));
    return ret;
  }

  /**
   * Add all fields of the result in the layout of format version 1.0 as child elements (in no
   * namespace) to the provided element. The source document of the result is not written, because
   * format version 1.0 does not know it.
   *
   * @param aTarget
   *        The element to add to. May not be <code>null</code>.
   * @param aResult
   *        The result to add. May not be <code>null</code>.
   */
  public static void applyTo (@NonNull final IMicroElement aTarget, @NonNull final PhiveResult aResult)
  {
    ValueEnforcer.notNull (aTarget, "Target");
    ValueEnforcer.notNull (aResult, "Result");

    _addIfNotNull (aTarget,
                   CPhiveResult.VALIDATION_DATETIME,
                   aResult.validationDateTime () == null ? null
                                                         : PDTWebDateHelper.getAsStringXSD (aResult.validationDateTime ()));
    if (aResult.validationSource () != null)
      aTarget.addChild (getAsXML (aResult.validationSource (), CPhiveResult.VALIDATION_SOURCE));
    if (aResult.ves () != null)
      aTarget.addChild (getAsXML (aResult.ves (), CPhiveResult.VES));
    _addIfNotNull (aTarget, CPhiveResult.SUCCESS, Boolean.valueOf (aResult.success ()));
    _addIfNotNull (aTarget, CPhiveResult.INTERRUPTED, Boolean.valueOf (aResult.interrupted ()));
    _addIfNotNull (aTarget, CPhiveResult.MOST_SEVERE_ERROR_LEVEL, aResult.mostSevereErrorLevel ());
    for (final PhiveResultLayer aLayer : aResult.results ())
      aTarget.addChild (getAsXML (aLayer, CPhiveResult.XML_RESULT));
    _addIfNotNull (aTarget, CPhiveResult.DURATION_MS, aResult.durationMS ());
  }

  /**
   * @param aResult
   *        The result to convert. May not be <code>null</code>.
   * @param sElementName
   *        The name of the element to create. May neither be <code>null</code> nor empty.
   * @return A new element in no namespace in the layout of format version 1.0. Never
   *         <code>null</code>.
   */
  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResult aResult,
                                        @NonNull @Nonempty final String sElementName)
  {
    final IMicroElement ret = new MicroElement (sElementName);
    applyTo (ret, aResult);
    return ret;
  }
}
