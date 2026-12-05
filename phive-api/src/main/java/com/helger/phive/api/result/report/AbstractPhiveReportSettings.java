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
package com.helger.phive.api.result.report;

import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.trait.IGenericImplTrait;
import com.helger.collection.commons.CommonsEnumMap;
import com.helger.collection.commons.ICommonsMap;
import com.helger.diagnostics.error.IError;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.result.ValidationSourceDocument;
import com.helger.phive.api.result.label.EPhiveResultLabel;
import com.helger.schematron.svrl.SVRLResourceError;

/**
 * The settings shared by the HTML and the PDF report of validation results.
 *
 * @author Philip Helger
 * @param <IMPLTYPE>
 *        The implementation type
 * @since 13.0.0
 */
@NotThreadSafe
public abstract class AbstractPhiveReportSettings <IMPLTYPE extends AbstractPhiveReportSettings <IMPLTYPE>> implements
                                                  IGenericImplTrait <IMPLTYPE>
{
  /** By default the footer is shown */
  public static final boolean DEFAULT_SHOW_FOOTER = true;

  /**
   * The default error test extractor: the test of Schematron errors, <code>null</code> for all
   * other errors. The test column of a layer is only shown, if at least one error has a test.
   */
  public static final BiFunction <IError, Locale, String> DEFAULT_ERROR_TEST_EXTRACTOR = (aError,
                                                                                          aLocale) -> aError instanceof final SVRLResourceError aSVRLError ? aSVRLError.getTest ()
                                                                                                                                                           : null;

  private final Locale m_aDisplayLocale;
  private IValidationExecutorSet <?> m_aVES;
  private String m_sSourceData;
  private ValidationSourceDocument m_aSourceDocument;
  private String m_sVendorName;
  private String m_sVendorURL;
  private boolean m_bShowFooter = DEFAULT_SHOW_FOOTER;
  private BiFunction <IError, Locale, String> m_aErrorTestExtractor = DEFAULT_ERROR_TEST_EXTRACTOR;
  private final CommonsEnumMap <EPhiveResultLabel, String> m_aDefaultLabels;
  private final CommonsEnumMap <EPhiveResultLabel, String> m_aLabels;

  /**
   * Constructor
   *
   * @param aDisplayLocale
   *        The locale of the report. Determines the default labels and the number and date
   *        formatting. May not be <code>null</code>.
   */
  protected AbstractPhiveReportSettings (@NonNull final Locale aDisplayLocale)
  {
    ValueEnforcer.notNull (aDisplayLocale, "DisplayLocale");
    m_aDisplayLocale = aDisplayLocale;
    m_aDefaultLabels = EPhiveResultLabel.createLabelMap (aDisplayLocale);
    m_aLabels = m_aDefaultLabels.getClone ();
  }

  /**
   * @return The display locale as provided in the constructor. Never <code>null</code>.
   */
  @NonNull
  public final Locale getDisplayLocale ()
  {
    return m_aDisplayLocale;
  }

  /**
   * @return The VES to show. May be <code>null</code>.
   */
  @Nullable
  public final IValidationExecutorSet <?> getVES ()
  {
    return m_aVES;
  }

  /**
   * @param a
   *        The VES to show information about. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public final IMPLTYPE ves (@Nullable final IValidationExecutorSet <?> a)
  {
    m_aVES = a;
    return thisAsT ();
  }

  /**
   * @return The source data to show. May be <code>null</code>.
   */
  @Nullable
  public final String getSourceData ()
  {
    return m_sSourceData;
  }

  /**
   * @param s
   *        The source data (e.g. the XML content) to show with line numbers. May be
   *        <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public final IMPLTYPE sourceData (@Nullable final String s)
  {
    m_sSourceData = s;
    return thisAsT ();
  }

  /**
   * @return The source document to show. May be <code>null</code>.
   */
  @Nullable
  public final ValidationSourceDocument getValidationSourceDocument ()
  {
    return m_aSourceDocument;
  }

  /**
   * @param a
   *        The source document whose metadata should be shown. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public final IMPLTYPE validationSourceDocument (@Nullable final ValidationSourceDocument a)
  {
    m_aSourceDocument = a;
    return thisAsT ();
  }

  /**
   * @return The vendor name. May be <code>null</code>.
   */
  @Nullable
  public final String getVendorName ()
  {
    return m_sVendorName;
  }

  /**
   * @return The vendor URL. May be <code>null</code>.
   */
  @Nullable
  public final String getVendorURL ()
  {
    return m_sVendorURL;
  }

  /**
   * @param sName
   *        The name of the vendor that validated. May be <code>null</code>.
   * @param sURL
   *        The URL of the vendor. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public final IMPLTYPE vendor (@Nullable final String sName, @Nullable final String sURL)
  {
    m_sVendorName = sName;
    m_sVendorURL = sURL;
    return thisAsT ();
  }

  /**
   * @return <code>true</code> to show the footer.
   */
  public final boolean isShowFooter ()
  {
    return m_bShowFooter;
  }

  /**
   * @param b
   *        <code>true</code> to show the footer, <code>false</code> to hide it.
   * @return this for chaining
   */
  @NonNull
  public final IMPLTYPE showFooter (final boolean b)
  {
    m_bShowFooter = b;
    return thisAsT ();
  }

  /**
   * @return The error test extractor. May be <code>null</code>.
   */
  @Nullable
  public final BiFunction <IError, Locale, String> getErrorTestExtractor ()
  {
    return m_aErrorTestExtractor;
  }

  /**
   * @param a
   *        The function to extract the test of an error, shown in the column "Test". May be
   *        <code>null</code> to show no tests. Default is {@link #DEFAULT_ERROR_TEST_EXTRACTOR}.
   * @return this for chaining
   */
  @NonNull
  public final IMPLTYPE errorTestExtractor (@Nullable final BiFunction <IError, Locale, String> a)
  {
    m_aErrorTestExtractor = a;
    return thisAsT ();
  }

  /**
   * @param eLabel
   *        The label to get. May not be <code>null</code>.
   * @return The text of the label. Never <code>null</code>.
   */
  @NonNull
  public final String getLabel (@NonNull final EPhiveResultLabel eLabel)
  {
    ValueEnforcer.notNull (eLabel, "Label");
    return m_aLabels.get (eLabel);
  }

  /**
   * @return A copy of all labels. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public final ICommonsMap <EPhiveResultLabel, String> getAllLabels ()
  {
    return m_aLabels.getClone ();
  }

  /**
   * Set all labels at once. Labels not contained in the map are reset to the defaults of the
   * display locale.
   *
   * @param aLabels
   *        The labels to use. May not be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public final IMPLTYPE allLabels (@NonNull final Map <EPhiveResultLabel, String> aLabels)
  {
    ValueEnforcer.notNull (aLabels, "Labels");
    m_aLabels.setAll (m_aDefaultLabels);
    m_aLabels.putAll (aLabels);
    return thisAsT ();
  }

  /**
   * Set a single label.
   *
   * @param eLabel
   *        The label to set. May not be <code>null</code>.
   * @param sText
   *        The text to use. May not be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public final IMPLTYPE label (@NonNull final EPhiveResultLabel eLabel, @NonNull final String sText)
  {
    ValueEnforcer.notNull (eLabel, "Label");
    ValueEnforcer.notNull (sText, "Text");
    m_aLabels.put (eLabel, sText);
    return thisAsT ();
  }

  /**
   * Create the view model of the report.
   *
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @return The view model. Never <code>null</code>.
   */
  @NonNull
  public PhiveReportModel createReportModel (@NonNull final ValidationResultList aValidationResultList)
  {
    return PhiveReportModel.create (this, aValidationResultList);
  }
}
