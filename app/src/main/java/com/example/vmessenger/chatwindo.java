package com.example.vmessenger;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.squareup.picasso.Picasso;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;

import de.hdodenhof.circleimageview.CircleImageView;

public class chatwindo extends AppCompatActivity {
    private static final String TAG = "CHAT_WINDOW";
    private static final String BACKEND_URL = "http://10.0.2.2:3000/index-message";
    private static final String SUMMARY_URL = "http://127.0.0.1:3000/summarize-chat";

    // USER DETAILS
    String reciverimg;
    String reciverUid;
    String reciverName;
    String SenderUID;
    CircleImageView profile;
    TextView reciverNName;

    // FIREBASE
    FirebaseDatabase database;
    FirebaseAuth firebaseAuth;

    // PROFILE IMAGES
    public static String senderImg = "";
    public static String reciverIImg = "";

    // MESSAGE UI
    CardView sendbtn;
    EditText textmsg;
    RecyclerView messageAdpter;
    ArrayList<msgModelclass> messagesArrayList;
    messagesAdpter mmessagesAdpter;

    // AI SUMMARY AND HISTORY
    private Button summarizeChatButton;
    private Button summaryHistoryButton;
    private Button categorizeChatButton;
    private Button smartRemindersButton;
    private String latestSummary = "";
    private DatabaseReference summaryHistoryReference;

    // CHAT ROOMS
    String senderRoom;
    String reciverRoom;

    // SEMANTIC SEARCH TARGET
    private String targetMessageId = null;
    private String targetMessageText = null;
    private String targetMessageSenderId = null;
    private long targetMessageTimestamp = 0;
    private int targetMessagePosition = -1;
    private boolean openedFromSearch = false;

    // =========================================================
    // ON CREATE
    // =========================================================
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chatwindo);

        // Prepare the notification channel and request Android 13+ permission.
        ReminderScheduler.createNotificationChannel(this);
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 501);
        }

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        database = FirebaseDatabase.getInstance();
        firebaseAuth = FirebaseAuth.getInstance();
        SenderUID = firebaseAuth.getUid();

        if (SenderUID == null || SenderUID.isEmpty()) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Summary history is stored separately from chat messages.
        summaryHistoryReference = database.getReference()
                .child("user")
                .child(SenderUID)
                .child("summaryHistory");

        // Read receiver information.
        reciverUid = getIntent().getStringExtra("uid");
        reciverName = getIntent().getStringExtra("nameeee");
        reciverimg = getIntent().getStringExtra("reciverImg");

        // Read semantic search target information.
        targetMessageId = getIntent().getStringExtra("targetMessageId");
        targetMessageText = getIntent().getStringExtra("targetMessageText");
        targetMessageSenderId = getIntent().getStringExtra("targetMessageSenderId");
        targetMessageTimestamp = getIntent().getLongExtra("targetMessageTimestamp", 0);
        openedFromSearch = targetMessageId != null && !targetMessageId.isEmpty();
        reciverIImg = reciverimg != null ? reciverimg : "";
        messagesArrayList = new ArrayList<>();

        Log.d(TAG, "CHAT WINDOW OPENED");
        Log.d(TAG, "Current User = " + SenderUID);
        Log.d(TAG, "Receiver UID = " + reciverUid);
        Log.d(TAG, "Target Message ID = " + targetMessageId);

        // Find views.
        sendbtn = findViewById(R.id.sendbtnn);
        textmsg = findViewById(R.id.textmsg);
        reciverNName = findViewById(R.id.recivername);
        profile = findViewById(R.id.profileimgg);
        messageAdpter = findViewById(R.id.msgadpter);
        summarizeChatButton = findViewById(R.id.summarizeChatButton);
        summaryHistoryButton = findViewById(R.id.summaryHistoryButton);
        categorizeChatButton = findViewById(R.id.categorizeChatButton);
        smartRemindersButton = findViewById(R.id.smartRemindersButton);

        // SUMMARIZE BUTTON
        if (summarizeChatButton != null) {
            summarizeChatButton.setOnClickListener(
                    view -> summarizeCurrentChat()
            );
        }

        // SUMMARY HISTORY BUTTON
        if (summaryHistoryButton != null) {
            summaryHistoryButton.setOnClickListener(
                    view -> showSummaryHistory()
            );
        }

        // CATEGORIZE CHAT BUTTON (defined in activity_chatwindo.xml)
        if (categorizeChatButton != null) {
            categorizeChatButton.setOnClickListener(
                    view -> categorizeCurrentChat()
            );
        } else {
            Log.e(TAG, "categorizeChatButton was not found in activity_chatwindo.xml");
        }

        // SMART REMINDERS BUTTON
        if (smartRemindersButton != null) {
            smartRemindersButton.setOnClickListener(
                    view -> extractSmartReminders()
            );
        } else {
            Log.e(TAG, "smartRemindersButton was not found in activity_chatwindo.xml");
        }

        // RecyclerView setup.
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        messageAdpter.setLayoutManager(layoutManager);
        mmessagesAdpter = new messagesAdpter(chatwindo.this, messagesArrayList);
        messageAdpter.setAdapter(mmessagesAdpter);

        // Validate receiver.
        if (reciverUid == null
                || reciverUid.trim().isEmpty()
                || reciverUid.equals(SenderUID)) {

            String conversationId = getIntent().getStringExtra("conversationId");
            String recoveredUid = findOtherUserFromConversation(conversationId, SenderUID);

            if (recoveredUid != null
                    && !recoveredUid.isEmpty()
                    && !recoveredUid.equals(SenderUID)) {
                reciverUid = recoveredUid;
            } else {
                Toast.makeText(this, "Could not identify chat user", Toast.LENGTH_LONG).show();
                finish();
                return;
            }
        }

        // Create chat room IDs.
        senderRoom = SenderUID + reciverUid;
        reciverRoom = reciverUid + SenderUID;
        Log.d(TAG, "Sender Room = " + senderRoom);
        Log.d(TAG, "Receiver Room = " + reciverRoom);
        loadReceiverProfile();
        loadSenderProfile();
        loadChatMessages();
        setupSendButton();
    }

    // =========================================================
    // FIND OTHER USER FROM CONVERSATION ID
    // =========================================================
    private String findOtherUserFromConversation(
            String conversationId,
            String currentUserId
    ) {

        if (conversationId == null
                || conversationId.isEmpty()
                || currentUserId == null
                || currentUserId.isEmpty()) {
            return null;
        }

        if (conversationId.startsWith(currentUserId)) {
            String otherUid = conversationId.substring(currentUserId.length());
            if (!otherUid.isEmpty()) {
                return otherUid;
            }
        }

        if (conversationId.endsWith(currentUserId)) {
            String otherUid = conversationId.substring(0, conversationId.length() - currentUserId.length());
            if (!otherUid.isEmpty()) {
                return otherUid;
            }
        }
        return null;
    }

    // =========================================================
    // LOAD RECEIVER PROFILE
    // =========================================================
    private void loadReceiverProfile() {
        DatabaseReference userReference = database.getReference().child("user").child(reciverUid);
        userReference.addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!snapshot.exists()) {
                            reciverNName.setText(reciverName != null ? reciverName : "Chat");
                            if (reciverimg == null || reciverimg.isEmpty()) {
                                profile.setImageResource(
                                        R.drawable.photocamera
                                );
                            }
                            return;
                        }
                        String name = "";
                        Object nameValue = snapshot.child("name").getValue();
                        if (nameValue != null) {name = nameValue.toString();}
                        if (name.isEmpty()) {
                            Object usernameValue = snapshot.child("username").getValue();
                            if (usernameValue != null) {
                                name = usernameValue.toString();
                            }
                        }

                        if (name.isEmpty() && reciverName != null) {
                            name = reciverName;
                        }

                        reciverName = name;
                        reciverNName.setText(name);

                        String image = "";
                        Object imageValue = snapshot.child("profilepic").getValue();

                        if (imageValue != null) {
                            image = imageValue.toString();
                        }

                        if (!image.isEmpty()) {
                            reciverimg = image;
                            reciverIImg = image;
                            Picasso.get().load(image).into(profile);

                        } else if (reciverimg != null && !reciverimg.isEmpty()) {

                            Picasso.get()
                                    .load(reciverimg)
                                    .into(profile);

                        } else {
                            profile.setImageResource(
                                    R.drawable.photocamera
                            );
                        }
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {
                        Log.e(TAG, "Receiver profile error", error.toException());
                    }
                }
        );
    }

    // =========================================================
    // LOAD SENDER PROFILE
    // =========================================================
    private void loadSenderProfile() {
        DatabaseReference reference = database.getReference().child("user").child(SenderUID);

        reference.addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()
                                && snapshot.child("profilepic")
                                .getValue() != null) {

                            senderImg = snapshot.child("profilepic").getValue().toString();
                        } else {
                            senderImg = "";
                        }
                        if (mmessagesAdpter != null) {
                            mmessagesAdpter.notifyDataSetChanged();
                        }
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {
                        Log.e(
                                TAG,
                                "Sender profile error",
                                error.toException()
                        );
                    }
                }
        );
    }

    // =========================================================
    // LOAD CHAT MESSAGES
    // =========================================================
    private void loadChatMessages() {
        DatabaseReference primaryReference = database.getReference()
                        .child("chats")
                        .child(senderRoom)
                        .child("messages");

        primaryReference.addValueEventListener(new ValueEventListener() {
                    @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists() && snapshot.getChildrenCount() > 0) {
                            displayMessages(snapshot);
                        } else {
                            loadReverseRoom();
                        }
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {
                        Log.e(
                                TAG,
                                "Primary chat load failed",
                                error.toException()
                        );
                        loadReverseRoom();
                    }
                }
        );
    }

    // =========================================================
    // LOAD REVERSE CHAT ROOM
    // =========================================================
    private void loadReverseRoom() {
        DatabaseReference reverseReference = database.getReference()
                        .child("chats")
                        .child(reciverRoom)
                        .child("messages");

        reverseReference.addValueEventListener(new ValueEventListener() {
                    @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists() && snapshot.getChildrenCount() > 0) {
                            displayMessages(snapshot);
                        } else {
                            messagesArrayList.clear();
                            mmessagesAdpter.notifyDataSetChanged();
                            Log.d(
                                    TAG,
                                    "No messages found in either chat room"
                            );
                        }
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {
                        Log.e(
                                TAG,
                                "Reverse chat load failed",
                                error.toException()
                        );
                    }
                }
        );
    }

    // =========================================================
    // DISPLAY MESSAGES AND FIND SEARCH RESULT
    // =========================================================
    private void displayMessages(DataSnapshot snapshot) {
        messagesArrayList.clear();
        targetMessagePosition = -1;
        int position = 0;
        for (DataSnapshot dataSnapshot : snapshot.getChildren()) {

            msgModelclass message = dataSnapshot.getValue(msgModelclass.class);
            if (message == null) {
                continue;
            }

            messagesArrayList.add(message);

            String firebaseMessageId = dataSnapshot.getKey();

            if (targetMessageId != null
                    && firebaseMessageId != null
                    && targetMessageId.equals(firebaseMessageId)) {

                targetMessagePosition = position;
            }
            position++;
        }

        mmessagesAdpter.notifyDataSetChanged();

        if (targetMessagePosition >= 0) {
            final int finalPosition = targetMessagePosition;
            mmessagesAdpter.setHighlightedPosition(
                    finalPosition
            );

            messageAdpter.post(() -> {
                RecyclerView.LayoutManager manager = messageAdpter.getLayoutManager();
                if (manager instanceof LinearLayoutManager) {
                    LinearLayoutManager linearManager = (LinearLayoutManager) manager;
                    linearManager.scrollToPositionWithOffset(
                            finalPosition,
                            250
                    );
                }
            });

        } else {
            if (!openedFromSearch && !messagesArrayList.isEmpty()) {
                messageAdpter.post(() -> messageAdpter.scrollToPosition(messagesArrayList.size() - 1));
            }

            if (openedFromSearch) {
                Log.w(
                        TAG,
                        "Target message ID was not found in this chat"
                );
            }
        }
    }

    // =========================================================
    // SEND MESSAGE
    // =========================================================
    private void setupSendButton() {
        sendbtn.setOnClickListener(view -> {
            String message = textmsg.getText().toString().trim();
            if (message.isEmpty()) {
                Toast.makeText(
                        this,
                        "Enter The Message First",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            if (senderRoom == null || reciverRoom == null) {
                Toast.makeText(
                        this,
                        "Chat connection error",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            textmsg.setText("");
            Date date = new Date();
            msgModelclass messagess = new msgModelclass(message, SenderUID, date.getTime());

            DatabaseReference senderMessageRef = database.getReference()
                            .child("chats")
                            .child(senderRoom)
                            .child("messages")
                            .push();

            String messageId = senderMessageRef.getKey();

            if (messageId == null) {
                Toast.makeText(
                        this,
                        "Could not create message",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            senderMessageRef.setValue(messagess).addOnSuccessListener(unused -> {
                        database.getReference()
                                .child("chats")
                                .child(reciverRoom)
                                .child("messages")
                                .child(messageId)
                                .setValue(messagess);

                        indexMessageToBackend(
                                messageId,
                                senderRoom,
                                SenderUID,
                                message,
                                date.getTime()
                        );
                    })
                    .addOnFailureListener(error -> {

                        Toast.makeText(
                                this,
                                "Message failed to send",
                                Toast.LENGTH_SHORT
                        ).show();

                        Log.e(
                                TAG,
                                "Firebase message error",
                                error
                        );
                    });
        });
    }

    // =========================================================
    // SEMANTIC MESSAGE INDEXING
    // =========================================================
    private void indexMessageToBackend(
            String messageId,
            String conversationId,
            String senderId,
            String text,
            long timestamp
    ) {

        new Thread(() -> {

            HttpURLConnection connection = null;

            try {
                URL url = new URL(BACKEND_URL);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setRequestProperty(
                        "Content-Type",
                        "application/json; charset=UTF-8"
                );

                connection.setRequestProperty(
                        "Accept",
                        "application/json"
                );

                connection.setConnectTimeout(10000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);

                JSONObject json = new JSONObject();

                json.put("messageId", messageId);
                json.put("conversationId", conversationId);
                json.put("senderId", senderId);
                json.put("text", text);
                json.put("timestamp", timestamp);

                try (OutputStream outputStream = connection.getOutputStream()) {
                    outputStream.write(
                            json.toString().getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

                    outputStream.flush();
                }

                int responseCode = connection.getResponseCode();

                InputStream inputStream = responseCode >= 200
                                && responseCode < 300
                                ? connection.getInputStream()
                                : connection.getErrorStream();

                StringBuilder response = new StringBuilder();

                if (inputStream != null) {
                    try (BufferedReader reader =
                                 new BufferedReader(
                                         new InputStreamReader(
                                                 inputStream,
                                                 StandardCharsets.UTF_8
                                         )
                                 )) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            response.append(line);
                        }
                    }
                }

                Log.d(
                        "SEMANTIC_SEARCH",
                        "Index response code = " + responseCode
                );

                Log.d(
                        "SEMANTIC_SEARCH",
                        "Index response = " + response
                );

            } catch (Exception e) {
                Log.e(
                        "SEMANTIC_SEARCH",
                        "SEMANTIC BACKEND CONNECTION ERROR",
                        e
                );

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }

        }).start();
    }

    // =========================================================
    // SUMMARIZE CURRENT CHAT
    // =========================================================
    private void summarizeCurrentChat() {
        if (senderRoom == null || senderRoom.isEmpty()) {
            Toast.makeText(
                    this,
                    "Chat is not ready yet.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (summarizeChatButton != null) {
            summarizeChatButton.setEnabled(false);
            summarizeChatButton.setText("Summarizing...");
        }

        DatabaseReference messagesRef = database.getReference()
                        .child("chats")
                        .child(senderRoom)
                        .child("messages");

        messagesRef.addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                        JSONArray messagesJson = new JSONArray();

                        for (DataSnapshot item : snapshot.getChildren()) {

                            String messageText = item.child("message").getValue(String.class);

                            String senderId = item.child("senderid").getValue(String.class);

                            Object timestampValue = item.child("timeStamp").getValue();

                            long timestamp =
                                    timestampValue instanceof Number
                                            ? ((Number) timestampValue)
                                            .longValue()
                                            : 0L;

                            if (messageText == null
                                    || messageText.trim().isEmpty()) {
                                continue;
                            }

                            try {
                                JSONObject messageObject = new JSONObject();

                                messageObject.put(
                                        "text",
                                        messageText
                                );

                                messageObject.put(
                                        "senderId",
                                        senderId == null
                                                ? ""
                                                : senderId
                                );

                                messageObject.put(
                                        "timestamp",
                                        timestamp
                                );

                                messagesJson.put(messageObject);

                            } catch (Exception e) {
                                Log.e(
                                        TAG,
                                        "Could not prepare message",
                                        e
                                );
                            }
                        }

                        if (messagesJson.length() == 0) {
                            resetSummaryButton();
                            Toast.makeText(
                                    chatwindo.this,
                                    "There are no messages to summarize yet.",
                                    Toast.LENGTH_LONG
                            ).show();
                            return;
                        }

                        // Send at most the latest 150 messages.
                        JSONArray latestMessages = new JSONArray();
                        int start = Math.max(0, messagesJson.length() - 150);
                        for (int i = start; i < messagesJson.length(); i++) {
                            latestMessages.put(
                                    messagesJson.opt(i)
                            );
                        }
                        requestChatSummary(latestMessages);
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {
                        resetSummaryButton();
                        Log.e(
                                TAG,
                                "Could not read messages for summary",
                                error.toException()
                        );

                        Toast.makeText(
                                chatwindo.this,
                                "Could not load messages for the summary.",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }

    // =========================================================
    // REQUEST AI SUMMARY
    // =========================================================
    private void requestChatSummary(JSONArray messagesJson) {

        new Thread(() -> {

            HttpURLConnection connection = null;

            String summary = null;
            String errorMessage = null;

            try {

                URL url = new URL(SUMMARY_URL);

                connection =
                        (HttpURLConnection) url.openConnection();

                connection.setRequestMethod("POST");

                connection.setRequestProperty(
                        "Content-Type",
                        "application/json; charset=UTF-8"
                );

                connection.setRequestProperty(
                        "Accept",
                        "application/json"
                );

                connection.setConnectTimeout(15000);
                connection.setReadTimeout(180000);
                connection.setDoOutput(true);

                JSONObject requestJson = new JSONObject();

                requestJson.put("messages", messagesJson);

                try (OutputStream outputStream = connection.getOutputStream()) {
                    outputStream.write(
                            requestJson.toString().getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );
                    outputStream.flush();
                }

                int responseCode = connection.getResponseCode();

                InputStream inputStream = responseCode >= 200
                                && responseCode < 300
                                ? connection.getInputStream()
                                : connection.getErrorStream();

                StringBuilder response = new StringBuilder();

                if (inputStream != null) {
                    try (BufferedReader reader =
                                 new BufferedReader(
                                         new InputStreamReader(
                                                 inputStream,
                                                 StandardCharsets.UTF_8
                                         )
                                 )) {

                        String line;

                        while ((line = reader.readLine()) != null) {
                            response.append(line);
                        }
                    }
                }

                Log.d(
                        TAG,
                        "Summary response code = " + responseCode
                );

                JSONObject responseJson = new JSONObject(response.toString());

                if (responseCode >= 200
                        && responseCode < 300
                        && responseJson.optBoolean(
                        "success",
                        false
                )) {

                    summary = responseJson.optString("summary", "").trim();

                    if (summary.isEmpty()) {
                        errorMessage = "The AI returned an empty summary. Please try again.";
                    }

                } else {
                    errorMessage = responseJson.optString("error", "Summary request failed (HTTP " + responseCode + ").");
                }

            } catch (Exception e) {
                Log.e(
                        TAG,
                        "Chat summary request failed",
                        e
                );

                errorMessage = "Could not connect to the summary service. Check that the backend is running.";

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }

            final String finalSummary = summary;
            final String finalError = errorMessage;

            runOnUiThread(() -> {
                resetSummaryButton();
                if (isFinishing() || isDestroyed()) {
                    return;
                }

                if (finalSummary != null && !finalSummary.isEmpty()) {
                    latestSummary = finalSummary;
                    // Automatically save every successful summary.
                    saveSummaryToHistory(finalSummary);
                    showSummaryDialog(finalSummary);

                } else {
                    Toast.makeText(chatwindo.this,
                            finalError == null
                                    ? "Could not create summary."
                                    : finalError,
                            Toast.LENGTH_LONG
                    ).show();
                }
            });

        }).start();
    }

    // =========================================================
    // SHOW SUMMARY DIALOG
    // =========================================================
    private void showSummaryDialog(String summary) {
        latestSummary = summary;

        int padding = (int) (16 * getResources().getDisplayMetrics().density);

        android.widget.LinearLayout mainLayout = new android.widget.LinearLayout(this);

        mainLayout.setOrientation(
                android.widget.LinearLayout.VERTICAL
        );

        mainLayout.setPadding(
                padding,
                padding,
                padding,
                padding
        );

        TextView summaryText = new TextView(this);

        summaryText.setText(summary);
        summaryText.setTextSize(14);
        summaryText.setTextIsSelectable(true);

        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(summaryText);

        int screenHeight = getResources().getDisplayMetrics().heightPixels;

        int summaryHeight = (int) (screenHeight * 0.50);

        mainLayout.addView(
                scrollView,
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        summaryHeight
                )
        );

        // Separate row for the three action buttons.
        android.widget.LinearLayout buttonLayout = new android.widget.LinearLayout(this);

        buttonLayout.setOrientation(android.widget.LinearLayout.HORIZONTAL
        );

        buttonLayout.setGravity(android.view.Gravity.CENTER
        );

        buttonLayout.setPadding(
                0,
                padding,
                0,
                0
        );

        android.widget.Button copyButton = new android.widget.Button(this);
        copyButton.setText("📋 Copy");
        copyButton.setTextSize(12);
        copyButton.setAllCaps(false);
        android.widget.Button shareButton = new android.widget.Button(this);
        shareButton.setText("📤 Share");
        shareButton.setTextSize(12);
        shareButton.setAllCaps(false);
        android.widget.Button historyButton = new android.widget.Button(this);
        historyButton.setText("📚 History");
        historyButton.setTextSize(12);
        historyButton.setAllCaps(false);

        android.widget.LinearLayout.LayoutParams copyParams =
                new android.widget.LinearLayout.LayoutParams(
                        0,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                );

        android.widget.LinearLayout.LayoutParams shareParams =
                new android.widget.LinearLayout.LayoutParams(
                        0,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                );

        android.widget.LinearLayout.LayoutParams historyParams =
                new android.widget.LinearLayout.LayoutParams(
                        0,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                );

        int margin = (int) (
                2 * getResources().getDisplayMetrics().density
        );

        copyParams.setMargins(0, 0, margin, 0);
        shareParams.setMargins(margin, 0, margin, 0);
        historyParams.setMargins(margin, 0, 0, 0);

        buttonLayout.addView(copyButton, copyParams);
        buttonLayout.addView(shareButton, shareParams);
        buttonLayout.addView(historyButton, historyParams);

        mainLayout.addView(
                buttonLayout,
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                )
        );

        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setTitle("✨ Chat Summary")
                        .setView(mainLayout)
                        .create();

        copyButton.setOnClickListener(
                view -> copySummary()
        );

        shareButton.setOnClickListener(
                view -> shareSummary()
        );

        historyButton.setOnClickListener(view -> {
            dialog.dismiss();
            showSummaryHistory();
        });

        dialog.show();

        if (dialog.getWindow() != null) {

            int screenWidth =
                    getResources().getDisplayMetrics().widthPixels;

            dialog.getWindow().setLayout(
                    (int) (screenWidth * 0.92),
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT
            );
        }
    }

    // =========================================================
    // COPY SUMMARY
    // =========================================================
    private void copySummary() {
        if (latestSummary == null || latestSummary.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "No summary available",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(
                        Context.CLIPBOARD_SERVICE
                );

        if (clipboard != null) {
            clipboard.setPrimaryClip(
                    ClipData.newPlainText(
                            "Chat Summary",
                            latestSummary
                    )
            );

            Toast.makeText(
                    this,
                    "Summary copied!",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // =========================================================
    // SHARE SUMMARY
    // =========================================================
    private void shareSummary() {
        if (latestSummary == null || latestSummary.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "No summary available",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(
                Intent.EXTRA_SUBJECT,
                "Chat Summary"
        );

        intent.putExtra(
                Intent.EXTRA_TEXT,
                latestSummary
        );

        startActivity(
                Intent.createChooser(
                        intent,
                        "Share Chat Summary"
                )
        );
    }

    // =========================================================
    // SAVE SUMMARY TO FIREBASE HISTORY
    // =========================================================
    private void saveSummaryToHistory(String summary) {
        if (summaryHistoryReference == null
                || senderRoom == null
                || summary == null
                || summary.trim().isEmpty()) {

            Log.e(
                    TAG,
                    "Cannot save summary: required data is missing"
            );
            return;
        }

        DatabaseReference itemReference = summaryHistoryReference.child(senderRoom).push();

        HashMap<String, Object> data = new HashMap<>();

        data.put("summary", summary.trim());
        data.put("conversationId", senderRoom);

        data.put(
                "otherUserId",
                reciverUid == null ? "" : reciverUid
        );

        data.put(
                "otherUserName",
                reciverName == null ? "Chat" : reciverName
        );

        data.put(
                "createdAt",
                System.currentTimeMillis()
        );

        itemReference.setValue(data).addOnSuccessListener(unused -> {
                    Log.d(
                            TAG,
                            "Summary saved to history"
                    );

                    Toast.makeText(
                            chatwindo.this,
                            "Summary saved!",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .addOnFailureListener(error -> {

                    Log.e(
                            TAG,
                            "Summary history save failed",
                            error
                    );
                    Toast.makeText(
                            chatwindo.this,
                            "Could not save summary: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // =========================================================
    // SHOW SUMMARY HISTORY
    // =========================================================
    private void showSummaryHistory() {
        if (summaryHistoryReference == null || senderRoom == null) {
            Toast.makeText(
                    this,
                    "Summary history is not ready",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        summaryHistoryReference
                .child(senderRoom)
                .orderByChild("createdAt")
                .addListenerForSingleValueEvent(
                        new ValueEventListener() {
                            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                                ArrayList<DataSnapshot> summaries = new ArrayList<>();

                                for (DataSnapshot child : snapshot.getChildren()) {
                                    summaries.add(child);
                                }

                                // Newest summaries first.
                                Collections.reverse(summaries);

                                if (summaries.isEmpty()) {
                                    new AlertDialog.Builder(
                                            chatwindo.this
                                    )
                                            .setTitle("📚 Summary History")
                                            .setMessage(
                                                    "No saved summaries for this conversation yet."
                                            )
                                            .setPositiveButton(
                                                    "OK",
                                                    null
                                            )
                                            .show();
                                    return;
                                }

                                String[] labels = new String[summaries.size()];

                                for (int i = 0; i < summaries.size(); i++) {
                                    DataSnapshot item = summaries.get(i);

                                    Object timeValue = item.child("createdAt").getValue();

                                    String date = "Saved summary";

                                    if (timeValue instanceof Number) {
                                        date = android.text.format.DateFormat.format("dd MMM yyyy, hh:mm a", new Date(
                                                                        ((Number) timeValue).longValue())).toString();
                                    }

                                    String preview = item.child("summary").getValue(String.class);

                                    if (preview == null) {
                                        preview = "";
                                    }

                                    preview = preview.replace('\n', ' ');

                                    if (preview.length() > 80) {
                                        preview = preview.substring(0, 80) + "...";
                                    }

                                    labels[i] = date + "\n" + preview;
                                }

                                new AlertDialog.Builder(
                                        chatwindo.this
                                )
                                        .setTitle("📚 Summary History")
                                        .setItems(
                                                labels,
                                                (dialog, which) -> {

                                                    String saved =
                                                            summaries.get(which)
                                                                    .child("summary")
                                                                    .getValue(
                                                                            String.class
                                                                    );

                                                    if (saved != null
                                                            && !saved.trim()
                                                            .isEmpty()) {

                                                        latestSummary = saved;

                                                        showSummaryDialog(saved);
                                                    }
                                                }
                                        )
                                        .setNegativeButton(
                                                "Close",
                                                null
                                        )
                                        .show();
                            }

                            @Override
                            public void onCancelled(@NonNull DatabaseError error) {
                                Log.e(
                                        TAG,
                                        "Summary history load failed",
                                        error.toException()
                                );

                                Toast.makeText(
                                        chatwindo.this,
                                        "Could not load summary history: "
                                                + error.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        }
                );
    }

    // =========================================================
    // AUTOMATIC CONVERSATION CATEGORIZATION
    // =========================================================
    private void categorizeCurrentChat() {
        if (senderRoom == null || senderRoom.isEmpty()) {
            Toast.makeText(this, "Chat is not ready yet.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (categorizeChatButton != null) {
            categorizeChatButton.setEnabled(false);
            categorizeChatButton.setText("Categorizing...");
        }

        DatabaseReference messagesRef = database.getReference()
                .child("chats")
                .child(senderRoom)
                .child("messages");

        messagesRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                JSONArray messagesJson = new JSONArray();

                for (DataSnapshot item : snapshot.getChildren()) {
                    String messageText = item.child("message").getValue(String.class);

                    if (messageText == null || messageText.trim().isEmpty()) {
                        continue;
                    }

                    try {
                        JSONObject messageObject = new JSONObject();
                        messageObject.put("text", messageText.trim());
                        messagesJson.put(messageObject);
                    } catch (Exception e) {
                        Log.e(TAG, "Could not prepare categorization message", e);
                    }
                }

                if (messagesJson.length() == 0) {
                    resetCategorizeButton();
                    Toast.makeText(
                            chatwindo.this,
                            "There are no messages to categorize yet.",
                            Toast.LENGTH_LONG
                    ).show();
                    return;
                }

                JSONArray latestMessages = new JSONArray();
                int start = Math.max(0, messagesJson.length() - 150);

                for (int i = start; i < messagesJson.length(); i++) {
                    latestMessages.put(messagesJson.opt(i));
                }
                requestChatCategorization(latestMessages);
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                resetCategorizeButton();
                Toast.makeText(
                        chatwindo.this,
                        "Could not load messages: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    private void requestChatCategorization(JSONArray messagesJson) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            String category = null;
            String reason = "";
            double confidence = 0;
            String errorMessage = null;

            try {
                URL url = new URL("http://127.0.0.1:3000/categorize-chat");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setRequestProperty(
                        "Content-Type",
                        "application/json; charset=UTF-8"
                );
                connection.setRequestProperty("Accept", "application/json");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(120000);
                connection.setDoOutput(true);

                JSONObject requestJson = new JSONObject();
                requestJson.put("messages", messagesJson);

                try (OutputStream outputStream = connection.getOutputStream()) {
                    outputStream.write(
                            requestJson.toString().getBytes(StandardCharsets.UTF_8)
                    );
                    outputStream.flush();
                }

                int responseCode = connection.getResponseCode();
                InputStream inputStream =
                        responseCode >= 200 && responseCode < 300
                                ? connection.getInputStream()
                                : connection.getErrorStream();

                StringBuilder response = new StringBuilder();

                if (inputStream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            response.append(line);
                        }
                    }
                }

                JSONObject responseJson = new JSONObject(response.toString());

                if (responseCode >= 200
                        && responseCode < 300
                        && responseJson.optBoolean("success", false)) {
                    category = responseJson.optString("category", "").trim();
                    reason = responseJson.optString("reason", "").trim();
                    confidence = responseJson.optDouble("confidence", 0);

                    if (category.isEmpty()) {
                        errorMessage = "The AI returned an empty category.";
                    }
                } else {
                    errorMessage = responseJson.optString(
                            "message",
                            "Categorization failed (HTTP " + responseCode + ")."
                    );
                }
            } catch (Exception e) {
                Log.e(TAG, "Chat categorization request failed", e);
                errorMessage =
                        "Could not connect to the categorization service. Check that the backend is running.";
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }

            final String finalCategory = category;
            final String finalReason = reason;
            final double finalConfidence = confidence;
            final String finalError = errorMessage;

            runOnUiThread(() -> {
                resetCategorizeButton();

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                if (finalCategory != null && !finalCategory.isEmpty()) {
                    saveConversationCategory(
                            finalCategory,
                            finalConfidence,
                            finalReason
                    );
                    showCategoryDialog(
                            finalCategory,
                            finalConfidence,
                            finalReason
                    );
                } else {
                    Toast.makeText(
                            chatwindo.this,
                            finalError == null
                                    ? "Could not categorize this conversation."
                                    : finalError,
                            Toast.LENGTH_LONG
                    ).show();
                }
            });
        }).start();
    }

    private void saveConversationCategory(
            String category,
            double confidence,
            String reason
    ) {
        if (SenderUID == null || senderRoom == null) {
            return;
        }

        HashMap<String, Object> data = new HashMap<>();
        data.put("category", category);
        data.put("confidence", confidence);
        data.put("reason", reason);
        data.put("conversationId", senderRoom);
        data.put("otherUserId", reciverUid == null ? "" : reciverUid);
        data.put("otherUserName", reciverName == null ? "Chat" : reciverName);
        data.put("updatedAt", System.currentTimeMillis());

        database.getReference()
                .child("user")
                .child(SenderUID)
                .child("conversationCategories")
                .child(senderRoom)
                .setValue(data)
                .addOnSuccessListener(unused ->
                        Log.d(TAG, "Conversation category saved: " + category))
                .addOnFailureListener(error ->
                        Log.e(TAG, "Could not save conversation category", error));
    }

    private void showCategoryDialog(
            String category,
            double confidence,
            String reason
    ) {
        int percent = (int) Math.round(confidence * 100.0);

        String message =
                "Category: " + category
                        + "\nConfidence: " + percent + "%"
                        + "\n\nReason: "
                        + (reason == null || reason.trim().isEmpty()
                        ? "No additional explanation was provided."
                        : reason)
                        + "\n\nThis category has been saved for this conversation.";

        new AlertDialog.Builder(this)
                .setTitle("🏷 Conversation Category")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .setNeutralButton("Recategorize", (dialog, which) ->
                        categorizeCurrentChat())
                .show();
    }

    private void resetCategorizeButton() {
        runOnUiThread(() -> {
            if (categorizeChatButton != null) {
                categorizeChatButton.setEnabled(true);
                categorizeChatButton.setText("🏷 Categorize");
            }
        });
    }

    // =========================================================
    // SMART REMINDER EXTRACTION
    // =========================================================
    private void extractSmartReminders() {
        if (senderRoom == null || senderRoom.isEmpty()) {
            Toast.makeText(this, "Chat is not ready yet.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (smartRemindersButton != null) {
            smartRemindersButton.setEnabled(false);
            smartRemindersButton.setText("Finding reminders...");
        }

        DatabaseReference messagesRef = database.getReference()
                .child("chats")
                .child(senderRoom)
                .child("messages");

        messagesRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                JSONArray messagesJson = new JSONArray();

                for (DataSnapshot item : snapshot.getChildren()) {
                    String messageText = item.child("message").getValue(String.class);
                    String senderId = item.child("senderid").getValue(String.class);
                    Object timestampValue = item.child("timeStamp").getValue();
                    long timestamp = timestampValue instanceof Number ? ((Number) timestampValue).longValue() : 0L;

                    if (messageText == null || messageText.trim().isEmpty()) continue;

                    try {
                        JSONObject messageObject = new JSONObject();
                        messageObject.put("text", messageText.trim());
                        messageObject.put("senderId", senderId == null ? "" : senderId);
                        messageObject.put("timestamp", timestamp);
                        messagesJson.put(messageObject);
                    } catch (Exception e) {
                        Log.e(TAG, "Could not prepare reminder message", e);
                    }
                }

                if (messagesJson.length() == 0) {
                    resetSmartRemindersButton();
                    Toast.makeText(chatwindo.this, "No messages found in this conversation.", Toast.LENGTH_SHORT).show();
                    return;
                }
                sendReminderRequest(messagesJson);
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {
                resetSmartRemindersButton();
                Toast.makeText(chatwindo.this, "Could not read chat messages.", Toast.LENGTH_LONG).show();
                Log.e(TAG, "Reminder messages read failed", error.toException());
            }
        });
    }

    private void sendReminderRequest(JSONArray messagesJson) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            String responseText = "";
            String errorText = null;

            try {
                URL url = new URL("http://127.0.0.1:3000/extract-reminders");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                connection.setRequestProperty("Accept", "application/json");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(25000);
                connection.setDoOutput(true);

                JSONObject request = new JSONObject();
                request.put("messages", messagesJson);

                try (OutputStream outputStream = connection.getOutputStream()) {
                    outputStream.write(request.toString().getBytes(StandardCharsets.UTF_8));
                    outputStream.flush();
                }

                int responseCode = connection.getResponseCode();
                InputStream stream = responseCode >= 200 && responseCode < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder builder = new StringBuilder();

                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) builder.append(line);
                    }
                }

                responseText = builder.toString();
                if (responseCode < 200 || responseCode >= 300) {
                    errorText = "Server returned HTTP " + responseCode + ": " + responseText;
                }
            } catch (Exception e) {
                Log.e(TAG, "SMART REMINDER REQUEST ERROR", e);
                errorText = e.getMessage() == null ? "Could not connect to the reminder service." : e.getMessage();
            } finally {
                if (connection != null) connection.disconnect();
            }

            final String finalResponseText = responseText;
            final String finalErrorText = errorText;
            runOnUiThread(() -> {
                resetSmartRemindersButton();
                if (isFinishing() || isDestroyed()) return;

                if (finalErrorText != null) {
                    Toast.makeText(chatwindo.this,
                            "Smart Reminders failed: " + finalErrorText,
                            Toast.LENGTH_LONG).show();
                    return;
                }

                try {
                    JSONObject response = new JSONObject(finalResponseText);
                    if (!response.optBoolean("success", false)) {
                        Toast.makeText(chatwindo.this,
                                response.optString("message", "Reminder extraction failed."),
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    JSONArray reminders = response.optJSONArray("reminders");
                    showSmartRemindersDialog(reminders == null ? new JSONArray() : reminders);
                } catch (Exception e) {
                    Log.e(TAG, "Invalid reminder response", e);
                    Toast.makeText(chatwindo.this,
                            "The reminder service returned an invalid response.",
                            Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    private void showSmartRemindersDialog(JSONArray reminders) {
        if (reminders.length() == 0) {
            new AlertDialog.Builder(this)
                    .setTitle("🔔 Smart Reminders")
                    .setMessage("No clear tasks or deadlines were found in this conversation.\n\nTry messages that mention a task, deadline, meeting, or date.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        StringBuilder display = new StringBuilder();
        int scheduledCount = 0;
        int suggestionCount = 0;

        for (int i = 0; i < reminders.length(); i++) {
            JSONObject reminder = reminders.optJSONObject(i);
            if (reminder == null) continue;

            String title = reminder.optString("title", "Reminder").trim();
            String type = reminder.optString("type", "Task").trim();
            String date = reminder.optString("date", "").trim();
            String dateReference = reminder.optString("dateReference", "").trim();
            String reminderId = reminder.optString("id", "").trim();

            if (title.isEmpty() || "null".equalsIgnoreCase(title)) {
                title = "Reminder";
            }

            if (reminderId.isEmpty() || "null".equalsIgnoreCase(reminderId)) {
                // Stable ID helps avoid creating duplicate alarms on repeated runs.
                reminderId = title + "_" + date;
            }

            boolean scheduled = ReminderScheduler.schedule(
                    chatwindo.this,
                    reminderId,
                    title,
                    date
            );

            if (scheduled) {
                scheduledCount++;
            } else {
                suggestionCount++;
            }

            display.append(i + 1).append(". ").append(title)
                    .append("\nType: ").append(type);

            if (!date.isEmpty() && !"null".equalsIgnoreCase(date)
                    && !"Not specified".equalsIgnoreCase(date)) {
                display.append("\nDate: ").append(date);
            } else if (!dateReference.isEmpty()
                    && !"null".equalsIgnoreCase(dateReference)) {
                display.append("\nDate mentioned: ").append(dateReference)
                        .append(" (exact date could not be resolved)");
            } else {
                display.append("\nDate: Not specified");
            }

            display.append("\nStatus: ")
                    .append(scheduled
                            ? "Notification scheduled for 9:00 AM"
                            : "Suggestion only — no future date scheduled")
                    .append("\n\n");
        }

        display.append("\nScheduled notifications: ").append(scheduledCount)
                .append("\nSuggestions only: ").append(suggestionCount)
                .append("\n\nNotifications are scheduled for 9:00 AM on the extracted date. " +
                        "Android may deliver inexact alarms slightly later. Allow notifications when prompted.");

        ScrollView scrollView = new ScrollView(this);
        TextView textView = new TextView(this);
        textView.setText(display.toString().trim());
        textView.setTextSize(15);
        int padding = (int) (18 * getResources().getDisplayMetrics().density);
        textView.setPadding(padding, padding, padding, padding);
        scrollView.addView(textView);

        new AlertDialog.Builder(this)
                .setTitle("🔔 Smart Reminders (" + reminders.length() + ")")
                .setView(scrollView)
                .setPositiveButton("OK", null)
                .show();
    }

    private void resetSmartRemindersButton() {
        runOnUiThread(() -> {
            if (smartRemindersButton != null) {
                smartRemindersButton.setEnabled(true);
                smartRemindersButton.setText("🔔 Smart Reminders");
            }
        });
    }

    // =========================================================
    // RESET SUMMARY BUTTON
    // =========================================================
    private void resetSummaryButton() {
        runOnUiThread(() -> {
            if (summarizeChatButton != null) {
                summarizeChatButton.setEnabled(true);
                summarizeChatButton.setText("✨ Summarize Chat"
                );
            }
        });
    }

    // =========================================================
    // SEMANTIC SEARCH SUPPORT
    // =========================================================
    public void openSemanticSearch(View view) {
        Intent intent = new Intent(chatwindo.this, SemanticSearchActivity.class);
        startActivity(intent);
    }

    public void openSemanticSearch() {
        Intent intent = new Intent(chatwindo.this, SemanticSearchActivity.class);
        startActivity(intent);
    }
}
