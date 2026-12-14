package com.mayanhvietnam.desktop;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Properties;

/**
 * Dịch vụ gửi email mã OTP khôi phục mật khẩu bằng chuẩn Jakarta Mail qua Gmail SMTP (STARTTLS cổng 587).
 */
final class OtpMailService {
    private OtpMailService() {}

    static void sendPasswordResetOtp(
            DatabaseConfig.SmtpConfig smtp,
            String recipientEmail,
            String recipientName,
            String otpCode,
            int expiresInMinutes) throws IOException {
        if (smtp == null || !smtp.isConfigured()) {
            throw new IOException(
                    "Chưa cấu hình tài khoản Gmail gửi OTP trong tệp local.properties.\n"
                    + "Hãy mở local.properties và điền SMTP_EMAIL cùng SMTP_APP_PASSWORD "
                    + "(Mật khẩu ứng dụng 16 ký tự tạo tại myaccount.google.com/apppasswords) rồi bấm gửi lại.");
        }

        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
        props.put("mail.smtp.host", smtp.host());
        props.put("mail.smtp.port", String.valueOf(smtp.port()));
        props.put("mail.smtp.connectiontimeout", "12000");
        props.put("mail.smtp.timeout", "12000");
        props.put("mail.smtp.writetimeout", "12000");

        String senderEmail = smtp.email().trim();
        String appPassword = smtp.cleanAppPassword();
        Session mailSession = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(senderEmail, appPassword);
            }
        });

        try {
            MimeMessage message = new MimeMessage(mailSession);
            message.setFrom(new InternetAddress(senderEmail, smtp.fromName(), StandardCharsets.UTF_8.name()));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientEmail, false));
            message.setSubject("[Máy Ảnh Việt Nam] Mã OTP khôi phục mật khẩu: " + otpCode, StandardCharsets.UTF_8.name());
            message.setSentDate(new Date());

            String safeName = (recipientName == null || recipientName.isBlank()) ? "Quý khách" : recipientName.trim();

            MimeBodyPart textPart = new MimeBodyPart();
            textPart.setText(buildPlainTextBody(safeName, otpCode, expiresInMinutes), StandardCharsets.UTF_8.name());

            MimeBodyPart htmlPart = new MimeBodyPart();
            htmlPart.setContent(buildHtmlBody(safeName, otpCode, expiresInMinutes), "text/html; charset=UTF-8");

            Multipart multipart = new MimeMultipart("alternative");
            multipart.addBodyPart(textPart);
            multipart.addBodyPart(htmlPart);
            message.setContent(multipart);

            Transport.send(message);
        } catch (AuthenticationFailedException authErr) {
            throw new IOException(
                    "Đăng nhập Gmail SMTP thất bại.\n"
                    + "Hãy kiểm tra lại SMTP_EMAIL và Mật khẩu ứng dụng 16 ký tự (App Password của Google, "
                    + "không dùng mật khẩu đăng nhập Gmail thường) trong tệp local.properties.",
                    authErr);
        } catch (MessagingException mailErr) {
            throw new IOException(
                    "Không thể gửi email OTP qua Gmail SMTP (" + smtp.host() + ":" + smtp.port() + ").\n"
                    + "Vui lòng kiểm tra kết nối Internet hoặc cấu hình SMTP trong local.properties.\nChi tiết: "
                    + mailErr.getMessage(),
                    mailErr);
        }
    }

    static String buildPlainTextBody(String displayName, String otpCode, int expiresInMinutes) {
        return "Xin chào " + displayName + ",\n\n"
                + "Bạn vừa yêu cầu khôi phục mật khẩu tài khoản trên phần mềm Máy Ảnh Việt Nam Desktop.\n\n"
                + "Mã OTP xác thực của bạn là: " + otpCode + "\n"
                + "- Hiệu lực: " + expiresInMinutes + " phút kể từ lúc gửi.\n"
                + "- Giới hạn: tối đa 5 lần nhập sai.\n\n"
                + "Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này và không chia sẻ mã OTP cho bất kỳ ai.\n\n"
                + "Trân trọng,\nMáy Ảnh Việt Nam";
    }

    static String buildHtmlBody(String displayName, String otpCode, int expiresInMinutes) {
        String safeName = escapeHtml(displayName);
        String safeOtp = escapeHtml(otpCode);
        return "<!DOCTYPE html><html lang='vi'><head><meta charset='UTF-8'></head>"
                + "<body style='margin:0;padding:24px;background:#f3f5f9;font-family:Segoe UI,Arial,sans-serif;color:#18212f'>"
                + "<div style='max-width:520px;margin:0 auto;background:#ffffff;border-radius:14px;border:1px solid #e2e8f0;overflow:hidden'>"
                + "<div style='background:#141a24;padding:20px 26px'>"
                + "<div style='color:#e8562a;font-weight:700;font-size:13px;letter-spacing:1px'>MÁY ẢNH VIỆT NAM</div>"
                + "<div style='color:#ffffff;font-weight:700;font-size:19px;margin-top:4px'>Khôi phục mật khẩu tài khoản</div>"
                + "</div>"
                + "<div style='padding:24px 26px;line-height:1.6;font-size:14px'>"
                + "<p style='margin:0 0 12px'>Xin chào <b>" + safeName + "</b>,</p>"
                + "<p style='margin:0 0 18px;color:#475569'>Hệ thống vừa nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn. "
                + "Vui lòng nhập mã OTP 6 chữ số dưới đây vào phần mềm <b>Máy Ảnh Việt Nam Desktop</b>:</p>"
                + "<div style='background:#fff5f0;border:1px dashed #e8562a;border-radius:12px;padding:18px;text-align:center;margin:0 0 18px'>"
                + "<div style='font-size:12px;color:#64748b;text-transform:uppercase;letter-spacing:1px'>Mã OTP xác thực</div>"
                + "<div style='font-size:32px;font-weight:800;letter-spacing:8px;color:#e8562a;margin-top:6px'>" + safeOtp + "</div>"
                + "</div>"
                + "<p style='margin:0 0 10px;font-size:13px;color:#475569'>• Mã có hiệu lực trong <b>" + expiresInMinutes + " phút</b> và tối đa <b>5 lần nhập sai</b>.<br/>"
                + "• Tuyệt đối không chia sẻ mã này cho bất kỳ ai.</p>"
                + "<p style='margin:16px 0 0;font-size:12px;color:#94a3b8'>Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này — mật khẩu hiện tại của bạn vẫn được giữ nguyên.</p>"
                + "</div></div></body></html>";
    }

    private static String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
