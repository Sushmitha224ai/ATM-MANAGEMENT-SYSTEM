
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.DecimalFormat;
import java.util.*;

public class ATMServer {

    static String correctPin = "1234";
    static double balance = 5000.00;
    static boolean loggedIn = false;

    static DecimalFormat money = new DecimalFormat("0.00");

    public static void main(String[] args) throws IOException {

        HttpServer server = HttpServer.create(
            new InetSocketAddress(8080), 0
        );

        // Java API for ATM operations
        server.createContext("/api/", ATMServer::handleAPI);

        // Serve the HTML webpage
        server.createContext("/", exchange -> {

            try {
                String html = Files.readString(
                    Path.of("index.html")
                );

                sendResponse(exchange, 200, html, "text/html");

            } catch (IOException e) {
                sendResponse(exchange, 500,
                    "Could not load index.html", "text/plain");
            }
        });

        server.start();

        System.out.println("ATM Server Started!");
        System.out.println("Open http://localhost:8080");
    }

    static void handleAPI(HttpExchange exchange)
            throws IOException {

        if (!exchange.getRequestMethod().equals("POST")) {
            sendResponse(exchange, 405,
                "POST method required", "text/plain");
            return;
        }

        String path = exchange.getRequestURI().getPath();

        String body = new String(
            exchange.getRequestBody().readAllBytes(),
            StandardCharsets.UTF_8
        );

        Map<String, String> data = new HashMap<>();

        for (String pair : body.split("&")) {

            String[] parts = pair.split("=", 2);

            if (parts.length == 2) {
                data.put(
                    URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                    URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                );
            }
        }

        String message = "";
        int status = 200;

        try {

            // LOGIN
            if (path.equals("/api/login")) {

                String pin = data.getOrDefault("pin", "");

                if (pin.equals(correctPin)) {
                    loggedIn = true;
                    message = "Login successful!";
                } else {
                    status = 400;
                    message = "Incorrect PIN!";
                }
            }

            // CHECK BALANCE
            else if (path.equals("/api/balance")) {

                if (!loggedIn) {
                    status = 401;
                    message = "Please login first!";
                } else {
                    message = "Current balance: Rs. "
                            + money.format(balance);
                }
            }

            // DEPOSIT
            else if (path.equals("/api/deposit")) {

                if (!loggedIn) {
                    status = 401;
                    message = "Please login first!";
                } else {

                    double amount = Double.parseDouble(
                        data.getOrDefault("amount", "0")
                    );

                    if (!Double.isFinite(amount) || amount <= 0) {
                        status = 400;
                        message = "Enter a valid amount!";
                    } else {
                        balance += amount;
                        message = "Deposit successful! New balance: Rs. "
                                + money.format(balance);
                    }
                }
            }

            // WITHDRAW
            else if (path.equals("/api/withdraw")) {

                if (!loggedIn) {
                    status = 401;
                    message = "Please login first!";
                } else {

                    double amount = Double.parseDouble(
                        data.getOrDefault("amount", "0")
                    );

                    if (!Double.isFinite(amount) || amount <= 0) {
                        status = 400;
                        message = "Enter a valid amount!";
                    } else if (amount > balance) {
                        status = 400;
                        message = "Insufficient balance!";
                    } else {
                        balance -= amount;
                        message = "Withdrawal successful! New balance: Rs. "
                                + money.format(balance);
                    }
                }
            }

            // CHANGE PIN
            else if (path.equals("/api/changePin")) {

                if (!loggedIn) {
                    status = 401;
                    message = "Please login first!";
                } else {

                    String oldPin =
                        data.getOrDefault("oldPin", "");

                    String newPin =
                        data.getOrDefault("newPin", "");

                    if (!oldPin.equals(correctPin)) {
                        status = 400;
                        message = "Incorrect old PIN!";
                    } else if (!newPin.matches("\\d{4}")) {
                        status = 400;
                        message = "New PIN must contain 4 digits!";
                    } else {
                        correctPin = newPin;
                        message = "PIN changed successfully!";
                    }
                }
            }

            // LOGOUT
            else if (path.equals("/api/logout")) {

                loggedIn = false;
                message = "Logged out successfully!";
            }

            else {
                status = 404;
                message = "Invalid operation!";
            }

        } catch (NumberFormatException e) {
            status = 400;
            message = "Please enter a valid number!";
        }

        sendResponse(exchange, status, message, "text/plain");
    }

    static void sendResponse(
        HttpExchange exchange,
        int status,
        String message,
        String contentType
    ) throws IOException {

        byte[] response = message.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
            "Content-Type", contentType + "; charset=UTF-8"
        );

        exchange.sendResponseHeaders(status, response.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(response);
        }
    }
}
