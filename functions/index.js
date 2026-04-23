const functions = require('firebase-functions');
const admin = require('firebase-admin');
const crypto = require('crypto');
const axios = require('axios');

admin.initializeApp();

const db = admin.firestore();
const PAYSTACK_SECRET_KEY = process.env.PAYSTACK_SECRET_KEY || 'sk_test_899bc490d45f615da0921607e8b8a335279113e5';

/**
 * Helper function to send notification (creates Firestore doc + FCM push)
 */
async function sendNotification({ stokvelId, type, title, message, data, targetProfileId, topic }) {
  // Create notification document in Firestore
  const notificationRef = db.collection('stokvels').doc(stokvelId)
    .collection('notifications').doc();

  await notificationRef.set({
    type: type,
    title: title,
    message: message,
    data: data || {},
    isRead: false,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    stokvelId: stokvelId,
    targetProfileId: targetProfileId || null
  });

  // Send FCM push notification
  const fcmMessage = {
    notification: {
      title: title,
      body: message
    },
    data: {
      type: type,
      stokvelId: stokvelId,
      navigateTo: data?.navigateTo || 'home',
      ...Object.fromEntries(
        Object.entries(data || {}).map(([k, v]) => [k, String(v)])
      )
    },
    android: {
      priority: 'high',
      notification: {
        sound: 'default',
        channelId: 'gudu_notifications'
      }
    }
  };

  try {
    if (topic) {
      // Send to topic (for admin notifications)
      await admin.messaging().send({ ...fcmMessage, topic: topic });
      console.log(`FCM sent to topic: ${topic}`);
    } else if (targetProfileId) {
      // Send to specific user via their FCM token
      const profileDoc = await db.collection('profiles').doc(targetProfileId).get();
      const fcmToken = profileDoc.data()?.fcmToken;
      if (fcmToken) {
        await admin.messaging().send({ ...fcmMessage, token: fcmToken });
        console.log(`FCM sent to profile: ${targetProfileId}`);
      }
    }
  } catch (fcmError) {
    console.log('FCM notification failed:', fcmError.message);
  }
}

/**
 * Firestore trigger for loan status changes
 * Sends notifications when loan status changes
 */
exports.onLoanStatusChange = functions.firestore
  .document('stokvels/{stokvelId}/loans/{loanId}')
  .onWrite(async (change, context) => {
    const { stokvelId, loanId } = context.params;

    // Handle new loan (creation)
    if (!change.before.exists && change.after.exists) {
      const loan = change.after.data();

      // New loan request - notify admin
      if (loan.status === 'pending') {
        await sendNotification({
          stokvelId,
          type: 'loan_request',
          title: 'New Loan Request',
          message: `${loan.memberName} requested R${loan.principalAmount.toFixed(2)}`,
          data: {
            loanId: loanId,
            navigateTo: 'loans_admin',
            amount: loan.principalAmount
          },
          topic: `stokvel_${stokvelId}_admin`
        });
        console.log(`Loan request notification sent for loan: ${loanId}`);
      }
      return;
    }

    // Handle loan update (status change)
    if (change.before.exists && change.after.exists) {
      const beforeData = change.before.data();
      const afterData = change.after.data();

      // Only process if status changed
      if (beforeData.status === afterData.status) {
        return;
      }

      const memberProfileId = afterData.profileId;
      const memberName = afterData.memberName;
      const amount = afterData.principalAmount;

      // Loan Approved - notify member
      if (afterData.status === 'approved') {
        await sendNotification({
          stokvelId,
          type: 'loan_approved',
          title: 'Loan Approved!',
          message: `Your loan of R${amount.toFixed(2)} has been approved`,
          data: {
            loanId: loanId,
            navigateTo: 'loans',
            amount: amount
          },
          targetProfileId: memberProfileId
        });
        console.log(`Loan approved notification sent to: ${memberProfileId}`);
      }

      // Loan Rejected - notify member
      if (afterData.status === 'rejected') {
        await sendNotification({
          stokvelId,
          type: 'loan_rejected',
          title: 'Loan Not Approved',
          message: `Your loan request of R${amount.toFixed(2)} was not approved`,
          data: {
            loanId: loanId,
            navigateTo: 'loans',
            amount: amount
          },
          targetProfileId: memberProfileId
        });
        console.log(`Loan rejected notification sent to: ${memberProfileId}`);
      }

      // Loan Disbursed - notify member
      if (afterData.status === 'disbursed') {
        await sendNotification({
          stokvelId,
          type: 'loan_disbursed',
          title: 'Money On The Way!',
          message: `R${amount.toFixed(2)} has been sent to your bank account`,
          data: {
            loanId: loanId,
            navigateTo: 'loans',
            amount: amount
          },
          targetProfileId: memberProfileId
        });
        console.log(`Loan disbursed notification sent to: ${memberProfileId}`);
      }
    }
  });

/**
 * Notify admin when a member requests to join (JOIN_REQUEST notification doc created)
 */
exports.onJoinRequest = functions.firestore
  .document('stokvels/{stokvelId}/notifications/{notificationId}')
  .onCreate(async (snap, context) => {
    const { stokvelId } = context.params;
    const data = snap.data();

    if (data.type !== 'JOIN_REQUEST') return null;

    const memberName = `${data.displayName || ''} ${data.surname || ''}`.trim() || 'Someone';

    try {
      await admin.messaging().send({
        topic: `stokvel_${stokvelId}_admin`,
        notification: {
          title: 'New Join Request',
          body: `${memberName} wants to join your stokvel`,
        },
        data: {
          type: 'JOIN_REQUEST',
          stokvelId,
          profileId: data.profileId || '',
          navigateTo: 'members',
        },
        android: {
          priority: 'high',
          notification: { sound: 'default', channelId: 'gudu_notifications' },
        },
      });
      console.log(`Join request FCM sent to stokvel_${stokvelId}_admin for ${memberName}`);
    } catch (err) {
      console.log('Join request FCM failed (non-fatal):', err.message);
    }

    return null;
  });

/**
 * Notify member when admin approves their join request
 * Triggers when members/{profileId} status changes PENDING → ACTIVE
 */
exports.onMemberApproved = functions.firestore
  .document('stokvels/{stokvelId}/members/{profileId}')
  .onUpdate(async (change, context) => {
    const { stokvelId, profileId } = context.params;
    const before = change.before.data();
    const after = change.after.data();

    // Only care about PENDING → ACTIVE
    if (before.status !== 'PENDING' || after.status !== 'ACTIVE') return null;

    const memberName = `${after.displayName || ''} ${after.surname || ''}`.trim() || 'Member';

    try {
      // Fetch stokvel name for the message
      const stokvelSnap = await db.collection('stokvels').doc(stokvelId).get();
      const stokvelName = stokvelSnap.exists ? (stokvelSnap.data().name || 'the stokvel') : 'the stokvel';

      // Send to the member's FCM token directly
      const profileSnap = await db.collection('profiles').doc(profileId).get();
      const fcmToken = profileSnap.exists ? profileSnap.data().fcmToken : null;

      if (fcmToken) {
        await admin.messaging().send({
          token: fcmToken,
          notification: {
            title: "You're in!",
            body: `Your request to join ${stokvelName} has been approved`,
          },
          data: {
            type: 'MEMBER_APPROVED',
            stokvelId,
            navigateTo: 'dashboard',
          },
          android: {
            priority: 'high',
            notification: { sound: 'default', channelId: 'gudu_notifications' },
          },
        });
        console.log(`Approval FCM sent to ${memberName} (${profileId})`);
      } else {
        console.log(`No FCM token for ${memberName} (${profileId}) — skipping push`);
      }
    } catch (err) {
      console.log('Member approval FCM failed (non-fatal):', err.message);
    }

    return null;
  });

/**
 * Verify Paystack webhook signature
 */
function verifyPaystackSignature(req, secret) {
  const hash = crypto
    .createHmac('sha512', secret)
    .update(JSON.stringify(req.body))
    .digest('hex');

  return hash === req.headers['x-paystack-signature'];
}

/**
 * Get list of banks from Paystack (for ZAR/South Africa)
 * GET /bank?country=south africa&currency=ZAR
 */
exports.getBanks = functions.https.onRequest(async (req, res) => {
  // Enable CORS
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'GET, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type, Authorization');

  if (req.method === 'OPTIONS') {
    return res.status(204).send('');
  }

  if (req.method !== 'GET') {
    return res.status(405).send('Method Not Allowed');
  }

  try {
    const response = await axios.get('https://api.paystack.co/bank', {
      params: {
        country: 'south africa',
        currency: 'ZAR'
      },
      headers: {
        'Authorization': `Bearer ${PAYSTACK_SECRET_KEY}`
      }
    });

    return res.status(200).json({
      success: true,
      banks: response.data.data
    });
  } catch (error) {
    console.error('Error fetching banks:', error.response?.data || error.message);
    return res.status(500).json({
      success: false,
      error: error.response?.data?.message || error.message
    });
  }
});

/**
 * Verify/Resolve bank account
 * GET /bank/resolve?account_number=XXXXXXXXXX&bank_code=XXX
 */
exports.verifyBankAccount = functions.https.onRequest(async (req, res) => {
  // Enable CORS
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type, Authorization');

  if (req.method === 'OPTIONS') {
    return res.status(204).send('');
  }

  try {
    const { accountNumber, bankCode } = req.method === 'GET' ? req.query : req.body;

    if (!accountNumber || !bankCode) {
      return res.status(400).json({
        success: false,
        error: 'accountNumber and bankCode are required'
      });
    }

    const response = await axios.get('https://api.paystack.co/bank/resolve', {
      params: {
        account_number: accountNumber,
        bank_code: bankCode
      },
      headers: {
        'Authorization': `Bearer ${PAYSTACK_SECRET_KEY}`
      }
    });

    return res.status(200).json({
      success: true,
      accountName: response.data.data.account_name,
      accountNumber: response.data.data.account_number,
      bankId: response.data.data.bank_id
    });
  } catch (error) {
    console.error('Error verifying account:', error.response?.data || error.message);
    return res.status(error.response?.status || 500).json({
      success: false,
      error: error.response?.data?.message || 'Could not verify account'
    });
  }
});

/**
 * Create Paystack Subaccount for admin
 * POST /subaccount
 */
exports.createSubaccount = functions.https.onRequest(async (req, res) => {
  // Enable CORS
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type, Authorization');

  if (req.method === 'OPTIONS') {
    return res.status(204).send('');
  }

  if (req.method !== 'POST') {
    return res.status(405).send('Method Not Allowed');
  }

  try {
    const {
      businessName,
      bankCode,
      accountNumber,
      percentageCharge,
      stokvelId,
      adminUserId
    } = req.body;

    if (!businessName || !bankCode || !accountNumber || !stokvelId) {
      return res.status(400).json({
        success: false,
        error: 'businessName, bankCode, accountNumber, and stokvelId are required'
      });
    }

    // Create subaccount on Paystack
    // percentage_charge: percentage that goes to MAIN account (stokvel)
    // The subaccount (admin) gets the rest
    // We'll use transaction_charge per-transaction to control exact splits
    const response = await axios.post('https://api.paystack.co/subaccount', {
      business_name: businessName,
      settlement_bank: bankCode,
      account_number: accountNumber,
      percentage_charge: percentageCharge || 0, // We'll use flat fees per transaction
      description: `Admin subaccount for stokvel: ${stokvelId}`
    }, {
      headers: {
        'Authorization': `Bearer ${PAYSTACK_SECRET_KEY}`,
        'Content-Type': 'application/json'
      }
    });

    const subaccountCode = response.data.data.subaccount_code;
    const subaccountId = response.data.data.id;

    // Update stokvel document with subaccount info
    await db.collection('stokvels').doc(stokvelId).update({
      adminBankDetails: {
        bankCode: bankCode,
        accountNumber: accountNumber,
        accountName: response.data.data.account_name || businessName,
        subaccountCode: subaccountCode,
        subaccountId: subaccountId,
        verified: true,
        createdAt: admin.firestore.FieldValue.serverTimestamp()
      },
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    });

    console.log(`Created subaccount ${subaccountCode} for stokvel ${stokvelId}`);

    return res.status(200).json({
      success: true,
      subaccountCode: subaccountCode,
      subaccountId: subaccountId,
      accountName: response.data.data.account_name
    });
  } catch (error) {
    console.error('Error creating subaccount:', error.response?.data || error.message);
    return res.status(error.response?.status || 500).json({
      success: false,
      error: error.response?.data?.message || error.message
    });
  }
});

/**
 * Update existing Paystack Subaccount
 * PUT /subaccount/:code
 */
exports.updateSubaccount = functions.https.onRequest(async (req, res) => {
  // Enable CORS
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'PUT, POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type, Authorization');

  if (req.method === 'OPTIONS') {
    return res.status(204).send('');
  }

  try {
    const {
      subaccountCode,
      businessName,
      bankCode,
      accountNumber,
      stokvelId
    } = req.body;

    if (!subaccountCode || !stokvelId) {
      return res.status(400).json({
        success: false,
        error: 'subaccountCode and stokvelId are required'
      });
    }

    const updateData = {};
    if (businessName) updateData.business_name = businessName;
    if (bankCode) updateData.settlement_bank = bankCode;
    if (accountNumber) updateData.account_number = accountNumber;

    // Update subaccount on Paystack
    const response = await axios.put(`https://api.paystack.co/subaccount/${subaccountCode}`, updateData, {
      headers: {
        'Authorization': `Bearer ${PAYSTACK_SECRET_KEY}`,
        'Content-Type': 'application/json'
      }
    });

    // Update stokvel document
    await db.collection('stokvels').doc(stokvelId).update({
      'adminBankDetails.bankCode': bankCode || admin.firestore.FieldValue.delete(),
      'adminBankDetails.accountNumber': accountNumber || admin.firestore.FieldValue.delete(),
      'adminBankDetails.accountName': response.data.data.account_name,
      'adminBankDetails.verified': true,
      'adminBankDetails.updatedAt': admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    });

    console.log(`Updated subaccount ${subaccountCode} for stokvel ${stokvelId}`);

    return res.status(200).json({
      success: true,
      accountName: response.data.data.account_name
    });
  } catch (error) {
    console.error('Error updating subaccount:', error.response?.data || error.message);
    return res.status(error.response?.status || 500).json({
      success: false,
      error: error.response?.data?.message || error.message
    });
  }
});

/**
 * Paystack Webhook Handler (1st Gen)
 * Handles contributions, loan repayments, and split payments
 */
exports.paystackWebhook = functions.https.onRequest(async (req, res) => {
  if (req.method !== 'POST') {
    return res.status(405).send('Method Not Allowed');
  }

  try {
    if (!verifyPaystackSignature(req, PAYSTACK_SECRET_KEY)) {
      console.error('Invalid webhook signature');
      return res.status(401).send('Invalid signature');
    }

    const event = req.body;

    if (event.event !== 'charge.success') {
      console.log(`Ignoring event type: ${event.event}`);
      return res.status(200).send('Event type not processed');
    }

    const paymentData = event.data;
    const reference = paymentData.reference;
    const amountInKobo = paymentData.amount;
    const amount = amountInKobo / 100;

    console.log(`Processing payment: ${reference}, Amount: R${amount}`);

    const isRepayment = reference.startsWith('repayment_');

    if (isRepayment) {
      // LOAN REPAYMENT FLOW - Delegate to handleChargeSuccess for unified handling
      // This ensures both webhooks use the same interest distribution logic
      return await handleChargeSuccess(paymentData, res);

    } else {
      // CONTRIBUTION FLOW (no split - all goes to stokvel pool)
      const contributionsQuery = await db.collectionGroup('contributions')
        .where('idempotencyKey', '==', reference)
        .limit(1)
        .get();

      if (contributionsQuery.empty) {
        console.error(`No contribution found for reference: ${reference}`);
        return res.status(404).send('Contribution not found');
      }

      const contributionDoc = contributionsQuery.docs[0];
      const contributionRef = contributionDoc.ref;
      const stokvelId = contributionRef.parent.parent.id;

      console.log(`Found contribution: ${contributionDoc.id} in stokvel: ${stokvelId}`);

      await db.runTransaction(async (transaction) => {
        const contribution = await transaction.get(contributionRef);
        const currentData = contribution.data();

        if (currentData.status === 'completed') {
          console.log(`Contribution already completed. Skipping duplicate.`);
          return;
        }

        if (currentData.amount !== amount) {
          throw new Error(`Amount mismatch: Expected ${currentData.amount}, got ${amount}`);
        }

        const stokvelRef = db.collection('stokvels').doc(stokvelId);
        const profileRef = db.collection('profiles').doc(currentData.profileId);

        transaction.update(contributionRef, {
          status: 'completed',
          completedAt: admin.firestore.FieldValue.serverTimestamp(),
          paystackResponse: {
            reference: paymentData.reference,
            status: paymentData.status,
            paidAt: paymentData.paid_at,
            channel: paymentData.channel,
            currency: paymentData.currency
          }
        });

        transaction.update(stokvelRef, {
          poolBalance: admin.firestore.FieldValue.increment(amount),
          totalContributions: admin.firestore.FieldValue.increment(amount),
          updatedAt: admin.firestore.FieldValue.serverTimestamp()
        });

        transaction.update(profileRef, {
          'stats.totalContributed': admin.firestore.FieldValue.increment(amount),
          updatedAt: admin.firestore.FieldValue.serverTimestamp()
        });

        console.log(`Contribution processed: R${amount} added to pool`);
      });

      // After transaction completes, send notification to stokvel members
      try {
        const contributionData = contributionsQuery.docs[0].data();
        const profileSnap = await db.collection('profiles').doc(contributionData.profileId).get();
        const profileData = profileSnap.exists ? profileSnap.data() : null;
        const contributorName = profileData
          ? `${profileData.displayName} ${profileData.surname}`.trim()
          : 'A member';

        await sendNotification({
          stokvelId,
          type: 'PAYMENT_RECEIVED',
          title: 'Contribution Received',
          message: `${contributorName} contributed R${amount.toFixed(2)} to the pool`,
          data: { navigateTo: 'activity', amount: String(amount), profileId: contributionData.profileId },
          topic: `stokvel_${stokvelId}_members`
        });
      } catch (notifyErr) {
        console.log('Contribution notification failed (non-fatal):', notifyErr.message);
      }
    }

    return res.status(200).json({
      success: true,
      message: 'Payment processed successfully'
    });

  } catch (error) {
    console.error('Webhook processing error:', error);
    return res.status(500).json({
      success: false,
      error: error.message
    });
  }
});

/**
 * Initialize Contribution
 * Creates a Firestore contribution record and returns a Paystack transaction reference.
 * POST body: { stokvelId, profileId, userId, amount, email }
 */
exports.initializeContribution = functions.https.onRequest(async (req, res) => {
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type');
  if (req.method === 'OPTIONS') return res.status(204).send('');
  if (req.method !== 'POST') return res.status(405).json({ success: false, error: 'Method not allowed' });

  try {
    const { stokvelId, profileId, userId, amount, email } = req.body;

    if (!stokvelId || !profileId || !userId || !amount || amount <= 0) {
      return res.status(400).json({ success: false, error: 'stokvelId, profileId, userId, and amount are required' });
    }

    // Cancel any stale pending contributions from the same user before creating a new one
    const pendingQuery = await db.collection('stokvels').doc(stokvelId)
      .collection('contributions')
      .where('userId', '==', userId)
      .where('status', '==', 'pending')
      .get();

    if (!pendingQuery.empty) {
      const batch = db.batch();
      pendingQuery.docs.forEach((d) => {
        batch.update(d.ref, { status: 'cancelled', cancelledAt: admin.firestore.FieldValue.serverTimestamp() });
      });
      await batch.commit();
    }

    const idempotencyKey = `contribution_${userId}_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;

    // Create Firestore contribution record
    const contributionRef = db.collection('stokvels').doc(stokvelId)
      .collection('contributions').doc(idempotencyKey);

    await contributionRef.set({
      profileId,
      userId,
      amount,
      status: 'pending',
      idempotencyKey,
      retryCount: 0,
      createdAt: admin.firestore.FieldValue.serverTimestamp()
    });

    // Always use a known-good fallback — user's stored email may have typos
    // (e.g. gmail.comm) which Paystack rejects. Paystack email is just for receipts.
    const resolvedEmail = 'noreply@gudustokvel.co.za';

    const amountInKobo = Math.round(amount * 100);
    const paystackPayload = {
      email: resolvedEmail,
      amount: amountInKobo,
      reference: idempotencyKey,
      currency: 'ZAR',
      callback_url: `https://gudu-pwa.vercel.app/contribute?ref=${idempotencyKey}`,
      metadata: {
        type: 'stokvel_contribution',
        stokvelId,
        profileId,
        contributionId: idempotencyKey,
      }
    };

    console.log(`[Contribution] Initializing: amount=${amountInKobo} ref="${idempotencyKey}"`);

    let paystackResponse;
    try {
      paystackResponse = await axios.post(
        'https://api.paystack.co/transaction/initialize',
        paystackPayload,
        { headers: { 'Authorization': `Bearer ${PAYSTACK_SECRET_KEY}`, 'Content-Type': 'application/json' } }
      );
    } catch (paystackErr) {
      const body = paystackErr.response?.data;
      console.error(`[Contribution] Paystack error status=${paystackErr.response?.status} body=${JSON.stringify(body)}`);
      throw new Error(body?.message || paystackErr.message);
    }

    const { access_code, authorization_url } = paystackResponse.data.data;
    console.log(`[Contribution] Paystack OK ref=${idempotencyKey}`);

    return res.status(200).json({
      success: true,
      contributionId: idempotencyKey,
      reference: idempotencyKey,
      accessCode: access_code,
      authorizationUrl: authorization_url,
    });

  } catch (err) {
    console.error('[initializeContribution] Final error:', err.message);
    return res.status(500).json({ success: false, error: err.message || 'Internal server error' });
  }
});

/**
 * Initialize Loan Repayment with Split Payment
 * Creates a Paystack transaction with subaccount split
 */
exports.initializeRepayment = functions.https.onRequest(async (req, res) => {
  // Enable CORS
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type, Authorization');

  if (req.method === 'OPTIONS') {
    return res.status(204).send('');
  }

  if (req.method !== 'POST') {
    return res.status(405).send('Method Not Allowed');
  }

  try {
    const {
      stokvelId,
      loanId,
      profileId,
      userId,
      amount, // Amount in Rands
      email,
      subaccountCode,
      interestAmount, // Total interest on the loan
      totalLoanAmount // Total amount to repay (principal + interest)
    } = req.body;

    if (!stokvelId || !loanId || !amount) {
      return res.status(400).json({
        success: false,
        error: 'stokvelId, loanId, and amount are required'
      });
    }

    const idempotencyKey = `repayment_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;
    const amountInKobo = Math.round(amount * 100);

    // NEW INTEREST DISTRIBUTION MODEL:
    // All payment goes to main account (no Paystack split)
    // In the webhook, we distribute interest:
    //   - Principal goes to pool
    //   - 15% of total loan interest goes to pool
    //   - 15% of total loan interest distributed equally to active profiles

    // Calculate interest portion of this payment for tracking
    let interestPortion = 0;
    let principalPortion = amount;
    if (interestAmount && totalLoanAmount && totalLoanAmount > 0) {
      const interestRatio = interestAmount / totalLoanAmount;
      interestPortion = amount * interestRatio;
      principalPortion = amount - interestPortion;
    }

    console.log(`Repayment calculation: Total=R${amount}, Principal=R${principalPortion.toFixed(2)}, Interest=R${interestPortion.toFixed(2)}`);

    // Create repayment record in Firestore first
    const repaymentData = {
      loanId: loanId,
      stokvelId: stokvelId,
      profileId: profileId || '',
      userId: userId || '',
      amount: amount,
      principalPortion: principalPortion,
      interestPortion: interestPortion,
      status: 'pending',
      idempotencyKey: idempotencyKey,
      createdAt: admin.firestore.FieldValue.serverTimestamp()
    };

    await db.collection('stokvels').doc(stokvelId)
      .collection('loans').doc(loanId)
      .collection('loanRepayments')
      .doc(idempotencyKey)
      .set(repaymentData);

    // Initialize Paystack transaction (all goes to main account - no split)
    const paystackPayload = {
      email: email || 'user@gudustokvel.com',
      amount: amountInKobo,
      reference: idempotencyKey,
      currency: 'ZAR',
      callback_url: `https://gudu-pwa.vercel.app/loans/repay/${loanId}?ref=${idempotencyKey}`,
      metadata: {
        type: 'loan_repayment',
        stokvelId: stokvelId,
        loanId: loanId,
        principalPortion: principalPortion,
        interestPortion: interestPortion
      }
    };

    const response = await axios.post('https://api.paystack.co/transaction/initialize', paystackPayload, {
      headers: {
        'Authorization': `Bearer ${PAYSTACK_SECRET_KEY}`,
        'Content-Type': 'application/json'
      }
    });

    console.log(`Repayment transaction initialized: ${idempotencyKey}`);

    return res.status(200).json({
      success: true,
      reference: idempotencyKey,
      authorizationUrl: response.data.data.authorization_url,
      accessCode: response.data.data.access_code
    });

  } catch (error) {
    console.error('Error initializing repayment:', error.response?.data || error.message);
    return res.status(500).json({
      success: false,
      error: error.response?.data?.message || error.message
    });
  }
});

/**
 * Disburse Loan - Manual disbursement by admin (Callable Function)
 * Creates transfer recipient and initiates Paystack transfer to borrower's bank
 */
exports.disburseLoan = functions.https.onCall(async (data, context) => {
  const { stokvelId, loanId } = data;

  if (!stokvelId || !loanId) {
    throw new functions.https.HttpsError('invalid-argument', 'stokvelId and loanId are required');
  }

  console.log(`Processing loan disbursement: ${loanId} in stokvel: ${stokvelId}`);

  try {
    // Get the loan
    const loanRef = db.collection('stokvels').doc(stokvelId).collection('loans').doc(loanId);
    const loanDoc = await loanRef.get();

    if (!loanDoc.exists) {
      throw new functions.https.HttpsError('not-found', 'Loan not found');
    }

    const loan = loanDoc.data();

    // Verify loan is in approved status
    if (loan.status !== 'approved') {
      throw new functions.https.HttpsError('failed-precondition', `Loan is not in approved status. Current status: ${loan.status}`);
    }

    // Verify bank details are present
    if (!loan.borrowerBankCode || !loan.borrowerAccountNumber) {
      throw new functions.https.HttpsError('failed-precondition', 'Borrower bank details are missing');
    }

    // Get stokvel to check pool balance
    const stokvelRef = db.collection('stokvels').doc(stokvelId);
    const stokvelDoc = await stokvelRef.get();
    const stokvel = stokvelDoc.data();

    if ((stokvel.poolBalance || 0) < loan.principalAmount) {
      throw new functions.https.HttpsError('failed-precondition', 'Insufficient pool balance');
    }

    // Step 1: Create Transfer Recipient on Paystack
    console.log(`Creating transfer recipient for ${loan.borrowerAccountNumber} at bank ${loan.borrowerBankCode}`);

    const recipientResponse = await axios.post('https://api.paystack.co/transferrecipient', {
      type: 'nuban', // For SA, use 'basa' for bank account
      name: loan.borrowerAccountName || loan.memberName,
      account_number: loan.borrowerAccountNumber,
      bank_code: loan.borrowerBankCode,
      currency: 'ZAR'
    }, {
      headers: {
        'Authorization': `Bearer ${PAYSTACK_SECRET_KEY}`,
        'Content-Type': 'application/json'
      }
    });

    const recipientCode = recipientResponse.data.data.recipient_code;
    console.log(`Created transfer recipient: ${recipientCode}`);

    // Step 2: Initiate Transfer
    const transferReference = `loan_disburse_${loanId}_${Date.now()}`;
    const amountInCents = Math.round(loan.principalAmount * 100);

    console.log(`Initiating transfer of R${loan.principalAmount} (${amountInCents} cents) to ${recipientCode}`);

    const transferResponse = await axios.post('https://api.paystack.co/transfer', {
      source: 'balance',
      amount: amountInCents,
      recipient: recipientCode,
      reason: `Loan disbursement - ${stokvel.name || 'Stokvel'} - Loan ID: ${loanId}`,
      reference: transferReference
    }, {
      headers: {
        'Authorization': `Bearer ${PAYSTACK_SECRET_KEY}`,
        'Content-Type': 'application/json'
      }
    });

    const transferStatus = transferResponse.data.data.status;
    const transferCode = transferResponse.data.data.transfer_code;

    console.log(`Transfer initiated: ${transferCode}, Status: ${transferStatus}`);

    // Step 3: Update loan and deduct from pool in a transaction
    await db.runTransaction(async (transaction) => {
      const freshLoan = await transaction.get(loanRef);
      if (freshLoan.data().status !== 'approved') {
        throw new Error('Loan status changed during processing');
      }

      const freshStokvel = await transaction.get(stokvelRef);
      if ((freshStokvel.data().poolBalance || 0) < loan.principalAmount) {
        throw new Error('Insufficient pool balance');
      }

      // Deduct from pool
      transaction.update(stokvelRef, {
        poolBalance: admin.firestore.FieldValue.increment(-loan.principalAmount),
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      });

      // Update loan status to disbursed
      // Set due date to 30 days from now
      const dueDate = Date.now() + (30 * 24 * 60 * 60 * 1000); // 30 days

      transaction.update(loanRef, {
        status: 'disbursed',
        recipientCode: recipientCode,
        transferReference: transferReference,
        transferStatus: transferStatus,
        amountDisbursed: loan.principalAmount,
        disbursedAt: admin.firestore.FieldValue.serverTimestamp(),
        dueDate: dueDate,
        nextPaymentDue: dueDate,
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      });

      // Update profile stats: totalBorrowed + outstandingDebt = totalAmount (principal + interest)
      const borrowerProfileRef = db.collection('profiles').doc(loan.profileId);
      transaction.update(borrowerProfileRef, {
        'stats.totalBorrowed': admin.firestore.FieldValue.increment(loan.totalAmount),
        'stats.outstandingDebt': admin.firestore.FieldValue.increment(loan.totalAmount),
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      });
    });

    console.log(`Loan ${loanId} disbursement completed. Transfer: ${transferCode}`);

    return {
      success: true,
      transferCode: transferCode,
      transferStatus: transferStatus,
      recipientCode: recipientCode
    };

  } catch (error) {
    console.error('Disbursement error:', error.response?.data || error.message);

    // If it's a Paystack error, provide more details
    if (error.response?.data) {
      throw new functions.https.HttpsError('internal', error.response.data.message || 'Paystack transfer failed');
    }

    throw new functions.https.HttpsError('internal', error.message);
  }
});

/**
 * Helper function to handle charge.success events (contributions and loan repayments)
 */
async function handleChargeSuccess(paymentData, res) {
  const reference = paymentData.reference;
  const amountInKobo = paymentData.amount;
  const amount = amountInKobo / 100;

  console.log(`Processing charge.success: ${reference}, Amount: R${amount}`);

  const isRepayment = reference.startsWith('repayment_');

  if (isRepayment) {
    // LOAN REPAYMENT FLOW WITH INTEREST DISTRIBUTION
    // Model: Principal → Pool, 50% interest → Borrower, 50% interest → All members (including borrower)
    const repaymentsQuery = await db.collectionGroup('loanRepayments')
      .where('idempotencyKey', '==', reference)
      .limit(1)
      .get();

    if (repaymentsQuery.empty) {
      console.error(`No loan repayment found for reference: ${reference}`);
      return res.status(404).send('Loan repayment not found');
    }

    const repaymentDoc = repaymentsQuery.docs[0];
    const repaymentRef = repaymentDoc.ref;
    const repaymentData = repaymentDoc.data();
    const stokvelId = repaymentData.stokvelId;
    const loanId = repaymentData.loanId;

    // Get principal and interest portions from repayment record
    const principalPortion = repaymentData.principalPortion || amount;
    const interestPortion = repaymentData.interestPortion || 0;

    // INTEREST DISTRIBUTION MODEL:
    // - Full repayment amount (principal + interest) goes back to pool
    // - 50% of interest ALSO credited to borrower as interestEarned bonus
    // - 50% of interest ALSO split equally among ALL active profiles
    // Pool grows by the full amount paid — members earn on top as a bonus
    const borrowerInterestCredit = interestPortion / 2;  // 50% to borrower
    const interestToDistribute = interestPortion / 2;     // 50% split among all members

    // Pool receives the full repayment amount (principal + interest)
    const poolShare = amount;

    console.log(`Repayment breakdown - Total: R${amount}, Principal: R${principalPortion.toFixed(2)}, Interest: R${interestPortion.toFixed(2)}`);
    console.log(`Interest distribution - Borrower credit: R${borrowerInterestCredit.toFixed(2)}, Split to all members: R${interestToDistribute.toFixed(2)}`);
    console.log(`Pool receives: R${poolShare.toFixed(2)} (full repayment)`);

    // Get stokvel to find active profiles
    const stokvelRef = db.collection('stokvels').doc(stokvelId);
    const stokvelDoc = await stokvelRef.get();
    const stokvelData = stokvelDoc.data();

    // ALWAYS fetch ALL active members directly from the authoritative subcollection
    // The `stokvelData.members` array is prone to sync issues during concurrent joins.
    const membersSnapshot = await db.collection('stokvels').doc(stokvelId)
      .collection('members').where('status', '==', 'ACTIVE').get();
    
    const activeProfileIds = membersSnapshot.docs.map(doc => doc.data().profileId);

    // Ensure creator is included (safety check for extremely old stokvels before subcollections)
    const creatorId = stokvelData.creatorId;
    if (creatorId && !activeProfileIds.includes(creatorId)) {
      activeProfileIds.push(creatorId);
      console.log(`Added creator ${creatorId} to active members (was missing from subcollection)`);
    }

    const activeProfileCount = activeProfileIds.length;

    // Calculate per-profile share (split among ALL members including borrower)
    const amountPerProfile = activeProfileCount > 0 ? interestToDistribute / activeProfileCount : 0;

    console.log(`Distributing R${interestToDistribute.toFixed(2)} to ${activeProfileCount} active profiles (R${amountPerProfile.toFixed(2)} each)`);

    // Get loan data for borrower info
    const loanRef = db.collection('stokvels').doc(stokvelId).collection('loans').doc(loanId);
    const loanDoc = await loanRef.get();
    const loanData = loanDoc.data();
    const borrowerName = loanData.memberName || 'Unknown';
    const borrowerProfileId = loanData.profileId || '';

    await db.runTransaction(async (transaction) => {
      const repayment = await transaction.get(repaymentRef);
      if (repayment.data().status === 'completed') {
        console.log('Repayment already completed. Skipping.');
        return;
      }

      const loan = await transaction.get(loanRef);
      const currentLoanData = loan.data();

      const newAmountRepaid = (currentLoanData.amountRepaid || 0) + amount;
      const newRemainingBalance = currentLoanData.totalAmount - newAmountRepaid;
      const isFullyRepaid = newRemainingBalance <= 0;

      // Update repayment record
      transaction.update(repaymentRef, {
        status: 'completed',
        completedAt: admin.firestore.FieldValue.serverTimestamp(),
        poolShare: poolShare,
        borrowerInterestCredit: borrowerInterestCredit,
        interestToDistribute: interestToDistribute,
        activeProfileCount: activeProfileCount,
        amountPerProfile: amountPerProfile
      });

      // Update loan
      transaction.update(loanRef, {
        amountRepaid: newAmountRepaid,
        remainingBalance: Math.max(0, newRemainingBalance),
        status: isFullyRepaid ? 'completed' : 'active',
        completedAt: isFullyRepaid ? admin.firestore.FieldValue.serverTimestamp() : null,
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      });

      let borrowerTotalEarned = 0;

      // Update stokvel pool balance
      transaction.update(stokvelRef, {
        poolBalance: admin.firestore.FieldValue.increment(poolShare),
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      });

      // INTEREST DISTRIBUTION
      // Step 1: Credit borrower with their 50% bonus (borrower credit)
      if (borrowerInterestCredit > 0 && borrowerProfileId) {
        // Add to aggregate value instead of separate transaction.update
        borrowerTotalEarned += borrowerInterestCredit;

        // Create InterestEarning record for borrower's credit
        const borrowerEarningRef = db.collection('profiles').doc(borrowerProfileId)
          .collection('interestEarnings').doc();

        transaction.set(borrowerEarningRef, {
          profileId: borrowerProfileId,
          stokvelId: stokvelId,
          loanId: loanId,
          repaymentId: repaymentDoc.id,
          amount: borrowerInterestCredit,
          type: 'borrower_credit',  // Mark as borrower credit (50% bonus)
          totalActiveProfiles: activeProfileCount,
          borrowerName: borrowerName,
          createdAt: admin.firestore.FieldValue.serverTimestamp()
        });

        console.log(`Borrower credit: R${borrowerInterestCredit.toFixed(2)} to ${borrowerName}`);
      }

      // Step 2: Distribute remaining 50% to ALL active members (including borrower)
      if (interestToDistribute > 0 && activeProfileCount > 0) {
        const distributionRef = db.collection('stokvels').doc(stokvelId)
          .collection('interestDistributions').doc();

        transaction.set(distributionRef, {
          stokvelId: stokvelId,
          loanId: loanId,
          repaymentId: repaymentDoc.id,
          repaymentAmount: amount,
          interestPortion: interestPortion,
          borrowerInterestCredit: borrowerInterestCredit,  // 50% to borrower
          distributedAmount: interestToDistribute,         // 50% split among all
          amountPerProfile: amountPerProfile,
          activeProfileCount: activeProfileCount,
          profileIds: activeProfileIds,
          borrowerProfileId: borrowerProfileId,
          borrowerName: borrowerName,
          createdAt: admin.firestore.FieldValue.serverTimestamp()
        });

        // Update each active profile's interestEarned (includes borrower getting their share)
        for (const profileId of activeProfileIds) {
          if (profileId === borrowerProfileId) {
            // Aggregate borrower earnings
            borrowerTotalEarned += amountPerProfile;
          } else {
            // Update other profile's interestEarned
            const profileRef = db.collection('profiles').doc(profileId);
            transaction.update(profileRef, {
              interestEarned: admin.firestore.FieldValue.increment(amountPerProfile),
              updatedAt: admin.firestore.FieldValue.serverTimestamp()
            });
          }

          // Create InterestEarning record for this profile
          const earningRef = db.collection('profiles').doc(profileId)
            .collection('interestEarnings').doc();

          transaction.set(earningRef, {
            profileId: profileId,
            stokvelId: stokvelId,
            loanId: loanId,
            repaymentId: repaymentDoc.id,
            amount: amountPerProfile,
            type: 'member_distribution',  // Mark as member distribution
            totalDistributed: interestToDistribute,
            totalActiveProfiles: activeProfileCount,
            borrowerName: borrowerName,
            createdAt: admin.firestore.FieldValue.serverTimestamp()
          });
        }

        console.log(`Member distribution: R${amountPerProfile.toFixed(2)} to ${activeProfileCount} profiles`);
      }

      // Step 3: Update borrower completely in a single transaction.update
      if (borrowerProfileId) {
        const borrowerDataRef = db.collection('profiles').doc(borrowerProfileId);
        const borrowerUpdates = {
          'stats.outstandingDebt': isFullyRepaid
            ? 0
            : admin.firestore.FieldValue.increment(-amount),
          updatedAt: admin.firestore.FieldValue.serverTimestamp()
        };

        if (borrowerTotalEarned > 0) {
          borrowerUpdates.interestEarned = admin.firestore.FieldValue.increment(borrowerTotalEarned);
        }

        transaction.update(borrowerDataRef, borrowerUpdates);
      }

      // Log total borrower earnings (credit + their share of distribution)
      if (borrowerProfileId && activeProfileIds.includes(borrowerProfileId)) {
        console.log(`Borrower total earning: R${borrowerTotalEarned.toFixed(2)} (R${borrowerInterestCredit.toFixed(2)} credit + R${amountPerProfile.toFixed(2)} share)`);
      }

      console.log(`Loan repayment processed: Total R${amount}, Pool R${poolShare.toFixed(2)} (principal only), Borrower credit R${borrowerInterestCredit.toFixed(2)}, Member distribution R${interestToDistribute.toFixed(2)}`);
    });

    // SEND INTEREST EARNING NOTIFICATIONS (outside transaction)
    try {
      // Notify all members (except borrower) about their interest earning
      if (interestToDistribute > 0 && activeProfileCount > 0) {
        for (const profileId of activeProfileIds) {
          if (profileId === borrowerProfileId) continue; // Skip borrower, they get a different notification

          await sendNotification({
            stokvelId,
            type: 'interest_earned',
            title: 'Interest Earned!',
            message: `You earned R${amountPerProfile.toFixed(2)} from ${borrowerName}'s loan repayment`,
            data: {
              navigateTo: 'earnings',
              amount: amountPerProfile,
              borrowerName: borrowerName,
              loanId: loanId
            },
            targetProfileId: profileId
          });
        }
        console.log(`Sent interest earning notifications to ${activeProfileCount - 1} members`);
      }

      // Notify borrower about their total earnings (credit + share)
      if (borrowerProfileId && (borrowerInterestCredit > 0 || amountPerProfile > 0)) {
        const totalBorrowerEarning = borrowerInterestCredit + (activeProfileIds.includes(borrowerProfileId) ? amountPerProfile : 0);
        await sendNotification({
          stokvelId,
          type: 'interest_earned',
          title: 'Interest Earned!',
          message: `You earned R${totalBorrowerEarning.toFixed(2)} from your loan repayment (R${borrowerInterestCredit.toFixed(2)} credit + R${amountPerProfile.toFixed(2)} share)`,
          data: {
            navigateTo: 'earnings',
            amount: totalBorrowerEarning,
            loanId: loanId
          },
          targetProfileId: borrowerProfileId
        });
        console.log(`Sent borrower earning notification to ${borrowerProfileId}`);
      }
    } catch (notifError) {
      console.log('Interest notification failed:', notifError.message);
      // Don't fail the payment for notification errors
    }

  } else {
    // CONTRIBUTION FLOW (no split - all goes to stokvel pool)
    const contributionsQuery = await db.collectionGroup('contributions')
      .where('idempotencyKey', '==', reference)
      .limit(1)
      .get();

    if (contributionsQuery.empty) {
      console.error(`No contribution found for reference: ${reference}`);
      return res.status(404).send('Contribution not found');
    }

    const contributionDoc = contributionsQuery.docs[0];
    const contributionRef = contributionDoc.ref;
    const stokvelId = contributionRef.parent.parent.id;
    const contributionData = contributionDoc.data();

    console.log(`Found contribution: ${contributionDoc.id} in stokvel: ${stokvelId}`);

    // Get member name for notification
    let memberName = 'A member';
    try {
      const profileDoc = await db.collection('profiles').doc(contributionData.profileId).get();
      if (profileDoc.exists) {
        memberName = profileDoc.data().displayName || 'A member';
      }
    } catch (e) {
      console.log('Could not fetch member name for notification');
    }

    await db.runTransaction(async (transaction) => {
      const contribution = await transaction.get(contributionRef);
      const currentData = contribution.data();

      if (currentData.status === 'completed') {
        console.log(`Contribution already completed. Skipping duplicate.`);
        return;
      }

      if (currentData.amount !== amount) {
        throw new Error(`Amount mismatch: Expected ${currentData.amount}, got ${amount}`);
      }

      const stokvelRef = db.collection('stokvels').doc(stokvelId);
      const profileRef = db.collection('profiles').doc(currentData.profileId);

      transaction.update(contributionRef, {
        status: 'completed',
        completedAt: admin.firestore.FieldValue.serverTimestamp(),
        paystackResponse: {
          reference: paymentData.reference,
          status: paymentData.status,
          paidAt: paymentData.paid_at,
          channel: paymentData.channel,
          currency: paymentData.currency
        }
      });

      transaction.update(stokvelRef, {
        poolBalance: admin.firestore.FieldValue.increment(amount),
        totalContributions: admin.firestore.FieldValue.increment(amount),
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      });

      transaction.update(profileRef, {
        'stats.totalContributed': admin.firestore.FieldValue.increment(amount),
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      });

      // Create notification for admin
      const notificationRef = db.collection('stokvels').doc(stokvelId)
        .collection('notifications').doc();

      transaction.set(notificationRef, {
        type: 'contribution',
        title: 'New Contribution',
        message: `${memberName} contributed R${amount.toFixed(2)}`,
        data: {
          contributionId: contributionDoc.id,
          profileId: currentData.profileId,
          amount: amount,
          memberName: memberName
        },
        isRead: false,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
        stokvelId: stokvelId
      });

      console.log(`Contribution processed: R${amount} added to pool`);
    });

    // Send FCM push notification to admin topic (outside transaction)
    try {
      await admin.messaging().send({
        topic: `stokvel_${stokvelId}_admin`,
        notification: {
          title: 'New Contribution',
          body: `${memberName} contributed R${amount.toFixed(2)}`
        },
        data: {
          type: 'contribution',
          stokvelId: stokvelId,
          amount: amount.toString()
        },
        android: {
          priority: 'high',
          notification: {
            sound: 'default',
            channelId: 'gudu_notifications'
          }
        }
      });
      console.log(`FCM notification sent to stokvel_${stokvelId}_admin`);
    } catch (fcmError) {
      // Don't fail the whole operation if FCM fails
      console.log('FCM notification failed (topic may have no subscribers):', fcmError.message);
    }
  }

  return res.status(200).json({
    success: true,
    message: 'Payment processed successfully'
  });
}

/**
 * Unified Paystack Webhook Handler
 * Handles BOTH charge events (contributions, repayments) AND transfer events (disbursements)
 */
// ─── Custom SMS OTP ────────────────────────────────────────────────────────────
// Replaces Firebase Phone Auth on web (Android still uses Firebase Phone Auth).
// Africa's Talking is used to send SMS.
// Set credentials with:
//   firebase functions:config:set africastalking.api_key="..." africastalking.username="..."
// Or set AFRICASTALKING_API_KEY and AFRICASTALKING_USERNAME in .env for v2 functions.

const AT_BASE_URL = 'https://api.africastalking.com/version1/messaging';

/**
 * subscribeToTopic — subscribes a web FCM token to a topic (server-side only).
 * POST body: { token, topic }
 */
exports.subscribeToTopic = functions.https.onRequest(async (req, res) => {
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type');
  if (req.method === 'OPTIONS') return res.status(204).send('');
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed' });

  const { token, topic } = req.body;
  if (!token || !topic) return res.status(400).json({ error: 'token and topic required' });

  try {
    await admin.messaging().subscribeToTopic([token], topic);
    console.log(`Web token subscribed to topic: ${topic}`);
    return res.status(200).json({ success: true });
  } catch (err) {
    console.error('subscribeToTopic error:', err.message);
    return res.status(500).json({ error: err.message });
  }
});

/**
 * sendOtp – generates a 6-digit OTP, stores it hashed in Firestore, and sends SMS.
 * POST body: { phone: "+27821234567" }
 */
exports.sendOtp = functions.https.onRequest(async (req, res) => {
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type');
  if (req.method === 'OPTIONS') return res.status(204).send('');
  if (req.method !== 'POST') return res.status(405).json({ success: false, error: 'Method not allowed' });

  const { phone } = req.body;

  if (!phone || !/^\+27\d{9}$/.test(phone)) {
    return res.status(400).json({ success: false, error: 'Invalid phone number. Expected format: +27XXXXXXXXX' });
  }

  // Firestore document key — strip leading '+' so it's a clean doc ID
  const phoneKey = phone.replace('+', '');
  const otpRef = db.collection('otpRequests').doc(phoneKey);

  // Rate limiting
  const existing = await otpRef.get();
  const now = Date.now();
  if (existing.exists) {
    const d = existing.data();
    // Minimum 60 s between requests
    if (d.lastSentAt && (now - d.lastSentAt) < 60000) {
      const waitSec = Math.ceil((60000 - (now - d.lastSentAt)) / 1000);
      return res.status(429).json({ success: false, error: `Please wait ${waitSec}s before requesting another code.` });
    }
    // Max 3 requests per 10-minute window
    const inWindow = d.windowStart && (now - d.windowStart) < 600000;
    if (inWindow && (d.sentCount ?? 0) >= 3) {
      return res.status(429).json({ success: false, error: 'Too many requests. Please try again in 10 minutes.' });
    }
  }

  // Generate OTP
  const code = Math.floor(100000 + Math.random() * 900000).toString();
  const codeHash = crypto.createHash('sha256').update(code).digest('hex');

  const isNewWindow = !existing.exists || !existing.data().windowStart || (now - existing.data().windowStart) >= 600000;

  await otpRef.set({
    codeHash,
    expiresAt: now + 300000, // 5 minutes
    attempts: 0,
    sentCount: isNewWindow ? 1 : (existing.data()?.sentCount ?? 0) + 1,
    lastSentAt: now,
    windowStart: isNewWindow ? now : (existing.data()?.windowStart ?? now),
  });

  // Always log for debugging (visible in Firebase Functions logs)
  console.log(`[OTP] Code for ${phone}: ${code}`);

  // Send SMS via Africa's Talking
  // Set these in functions/.env (never commit) or via Google Cloud Secret Manager
  const apiKey = process.env.AFRICASTALKING_API_KEY;
  const username = process.env.AFRICASTALKING_USERNAME;

  if (!apiKey || !username) {
    // No SMS credentials — return the code directly so the web client can auto-fill
    console.warn(`[OTP] No SMS credentials. Returning code in response for dev use.`);
    return res.status(200).json({ success: true, devCode: code });
  }

  const message = `Your Gudu verification code is: ${code}. Valid for 5 minutes. Do not share this code.`;

  try {
    const params = new URLSearchParams({ username, to: phone, message });
    const smsRes = await axios.post(AT_BASE_URL, params.toString(), {
      headers: { apiKey, 'Content-Type': 'application/x-www-form-urlencoded', 'Accept': 'application/json' },
    });
    console.log('[OTP] SMS sent:', JSON.stringify(smsRes.data));
    return res.status(200).json({ success: true });
  } catch (smsErr) {
    console.error('[OTP] SMS failed:', smsErr.response?.data || smsErr.message);
    // Roll back Firestore write on SMS failure
    await otpRef.delete().catch(() => {});
    return res.status(500).json({ success: false, error: 'Failed to send SMS. Please try again.' });
  }
});

/**
 * verifyOtp – validates the OTP, creates/finds a Firebase Auth user, returns a custom token.
 * POST body: { phone: "+27821234567", code: "123456" }
 * Returns: { success: true, customToken: "...", isNewUser: false }
 */
exports.verifyOtp = functions.https.onRequest(async (req, res) => {
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type');
  if (req.method === 'OPTIONS') return res.status(204).send('');
  if (req.method !== 'POST') return res.status(405).json({ success: false, error: 'Method not allowed' });

  try {
    const { phone, code } = req.body;

    if (!phone || !code) {
      return res.status(400).json({ success: false, error: 'phone and code are required' });
    }

    const phoneKey = phone.replace('+', '');
    const otpRef = db.collection('otpRequests').doc(phoneKey);
    const otpDoc = await otpRef.get();

    if (!otpDoc.exists) {
      return res.status(400).json({ success: false, error: 'No active OTP found. Please request a new code.' });
    }

    const otpData = otpDoc.data();
    const now = Date.now();

    if (now > otpData.expiresAt) {
      await otpRef.delete().catch(() => {});
      return res.status(400).json({ success: false, error: 'Code has expired. Please request a new one.' });
    }

    if ((otpData.attempts ?? 0) >= 5) {
      await otpRef.delete().catch(() => {});
      return res.status(400).json({ success: false, error: 'Too many failed attempts. Please request a new code.' });
    }

    const codeHash = crypto.createHash('sha256').update(String(code)).digest('hex');

    if (codeHash !== otpData.codeHash) {
      const newAttempts = (otpData.attempts ?? 0) + 1;
      await otpRef.update({ attempts: newAttempts }).catch(() => {});
      const remaining = Math.max(0, 5 - newAttempts);
      const msg = remaining > 0
        ? `Incorrect code. ${remaining} attempt${remaining !== 1 ? 's' : ''} remaining.`
        : 'Incorrect code. Please request a new one.';
      return res.status(400).json({ success: false, error: msg });
    }

    // Code is correct — delete OTP record
    await otpRef.delete().catch(() => {});

    // Find or create the Firebase Auth user for this phone number
    let uid;
    let isNewUser = false;

    try {
      const existingUser = await admin.auth().getUserByPhoneNumber(phone);
      uid = existingUser.uid;
    } catch (authErr) {
      if (authErr.code === 'auth/user-not-found') {
        const newUser = await admin.auth().createUser({ phoneNumber: phone });
        uid = newUser.uid;
        isNewUser = true;
      } else {
        throw authErr;
      }
    }

    // Check Firestore for user doc
    if (!isNewUser) {
      const userDoc = await db.collection('users').doc(uid).get();
      isNewUser = !userDoc.exists;
    }

    const customToken = await admin.auth().createCustomToken(uid);

    console.log(`[OTP] Verified for ${phone} (uid: ${uid}, isNewUser: ${isNewUser})`);

    return res.status(200).json({ success: true, customToken, isNewUser });

  } catch (err) {
    console.error('[verifyOtp] Unhandled error:', err);
    return res.status(500).json({ success: false, error: err.message || 'Internal server error' });
  }
});

exports.paystackTransferWebhook = functions.https.onRequest(async (req, res) => {
  if (req.method !== 'POST') {
    return res.status(405).send('Method Not Allowed');
  }

  try {
    if (!verifyPaystackSignature(req, PAYSTACK_SECRET_KEY)) {
      console.error('Invalid webhook signature');
      return res.status(401).send('Invalid signature');
    }

    const event = req.body;
    const eventType = event.event;

    console.log(`Received webhook event: ${eventType}`);

    // Handle charge.success events (contributions and loan repayments)
    if (eventType === 'charge.success') {
      return await handleChargeSuccess(event.data, res);
    }

    // Handle transfer events (loan disbursements)
    if (!eventType.startsWith('transfer.')) {
      console.log(`Ignoring unsupported event: ${eventType}`);
      return res.status(200).send('Event type not processed');
    }

    const transferData = event.data;
    const reference = transferData.reference;
    const transferStatus = transferData.status;

    // Only process loan disbursements (reference starts with loan_disburse_)
    if (!reference || !reference.startsWith('loan_disburse_')) {
      console.log(`Ignoring non-loan transfer: ${reference}`);
      return res.status(200).send('Not a loan disbursement');
    }

    // Extract loanId from reference (format: loan_disburse_{loanId}_{timestamp})
    const parts = reference.split('_');
    const loanId = parts[2]; // Index 2 is the loanId

    console.log(`Processing transfer for loan: ${loanId}, Status: ${transferStatus}`);

    // Find the loan by searching all stokvels
    const loansQuery = await db.collectionGroup('loans')
      .where('transferReference', '==', reference)
      .limit(1)
      .get();

    if (loansQuery.empty) {
      console.error(`No loan found for transfer reference: ${reference}`);
      return res.status(404).send('Loan not found');
    }

    const loanDoc = loansQuery.docs[0];
    const loanRef = loanDoc.ref;

    if (eventType === 'transfer.success') {
      // Transfer successful - update loan to active
      await loanRef.update({
        status: 'active',
        transferStatus: 'success',
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      });
      console.log(`Loan ${loanId} transfer successful - status updated to active`);

    } else if (eventType === 'transfer.failed') {
      // Transfer failed - revert to approved and refund pool
      const loan = loanDoc.data();
      const stokvelId = loanRef.parent.parent.id;

      await db.runTransaction(async (transaction) => {
        const stokvelRef = db.collection('stokvels').doc(stokvelId);

        // Refund pool balance
        transaction.update(stokvelRef, {
          poolBalance: admin.firestore.FieldValue.increment(loan.principalAmount),
          updatedAt: admin.firestore.FieldValue.serverTimestamp()
        });

        // Revert loan status
        transaction.update(loanRef, {
          status: 'approved',
          transferStatus: 'failed',
          disbursementError: transferData.reason || 'Transfer failed',
          amountDisbursed: 0,
          disbursedAt: null,
          updatedAt: admin.firestore.FieldValue.serverTimestamp()
        });
      });

      console.log(`Loan ${loanId} transfer failed - reverted to approved, pool refunded`);

    } else if (eventType === 'transfer.reversed') {
      // Transfer reversed - similar to failed
      const loan = loanDoc.data();
      const stokvelId = loanRef.parent.parent.id;

      await db.runTransaction(async (transaction) => {
        const stokvelRef = db.collection('stokvels').doc(stokvelId);

        transaction.update(stokvelRef, {
          poolBalance: admin.firestore.FieldValue.increment(loan.principalAmount),
          updatedAt: admin.firestore.FieldValue.serverTimestamp()
        });

        transaction.update(loanRef, {
          status: 'approved',
          transferStatus: 'reversed',
          disbursementError: 'Transfer was reversed',
          amountDisbursed: 0,
          disbursedAt: null,
          updatedAt: admin.firestore.FieldValue.serverTimestamp()
        });
      });

      console.log(`Loan ${loanId} transfer reversed - reverted to approved, pool refunded`);
    }

    return res.status(200).json({
      success: true,
      message: `Transfer ${eventType} processed`
    });

  } catch (error) {
    console.error('Transfer webhook error:', error);
    return res.status(500).json({
      success: false,
      error: error.message
    });
  }
});

/**
 * Daily cron — checks all active loans for overdue status.
 * If a loan is past its dueDate with remaining balance, applies 30% penalty
 * on the outstanding amount and resets dueDate to 30 days from now.
 * Notifies the borrower and admin when penalty is applied.
 */
exports.applyOverduePenalties = functions.pubsub
  .schedule('every 24 hours')
  .onRun(async () => {
    const now = Date.now();
    console.log(`[applyOverduePenalties] Running at ${new Date(now).toISOString()}`);

    // Find all active loans past their dueDate
    const loansSnap = await db.collectionGroup('loans')
      .where('status', 'in', ['active', 'disbursed'])
      .where('dueDate', '<', now)
      .get();

    console.log(`[applyOverduePenalties] Found ${loansSnap.size} overdue loan(s)`);

    for (const loanDoc of loansSnap.docs) {
      const loan = loanDoc.data();
      const remainingBalance = loan.remainingBalance ?? loan.totalAmount ?? 0;
      if (remainingBalance <= 0) continue; // already paid

      const stokvelId = loanDoc.ref.parent.parent.id;
      const loanId = loanDoc.id;

      const penalty = remainingBalance * 0.30;
      const newRemaining = remainingBalance + penalty;
      const newDueDate = now + (30 * 24 * 60 * 60 * 1000);
      const missedPayments = (loan.missedPayments || 0) + 1;

      try {
        await loanDoc.ref.update({
          remainingBalance: newRemaining,
          totalAmount: (loan.totalAmount || 0) + penalty,
          totalInterest: (loan.totalInterest || 0) + penalty,
          dueDate: newDueDate,
          nextPaymentDue: newDueDate,
          missedPayments: missedPayments,
          lastPenaltyAppliedAt: admin.firestore.FieldValue.serverTimestamp(),
          updatedAt: admin.firestore.FieldValue.serverTimestamp()
        });

        // Update borrower's outstandingDebt
        if (loan.profileId) {
          await db.collection('profiles').doc(loan.profileId).update({
            'stats.outstandingDebt': newRemaining,
            updatedAt: admin.firestore.FieldValue.serverTimestamp()
          });
        }

        // Notify borrower
        await sendNotification({
          stokvelId,
          type: 'LOAN_OVERDUE',
          title: 'Loan Overdue — Penalty Applied',
          message: `Your loan repayment was overdue. A 30% penalty of R${penalty.toFixed(2)} has been added. New balance: R${newRemaining.toFixed(2)}. New due date: ${new Date(newDueDate).toLocaleDateString('en-ZA', { day: 'numeric', month: 'long', year: 'numeric' })}.`,
          data: { navigateTo: 'loans', loanId },
          targetProfileId: loan.profileId
        });

        // Notify admin
        await sendNotification({
          stokvelId,
          type: 'LOAN_OVERDUE_ADMIN',
          title: 'Overdue Loan Penalty Applied',
          message: `${loan.memberName || 'A member'}'s loan was overdue. 30% penalty added. New balance: R${newRemaining.toFixed(2)}.`,
          data: { navigateTo: 'loans', loanId },
          topic: `stokvel_${stokvelId}_admin`
        });

        console.log(`[applyOverduePenalties] Penalty applied to loan ${loanId} in stokvel ${stokvelId}. New balance: R${newRemaining.toFixed(2)}`);
      } catch (err) {
        console.error(`[applyOverduePenalties] Failed for loan ${loanId}:`, err.message);
      }
    }

    return null;
  });
