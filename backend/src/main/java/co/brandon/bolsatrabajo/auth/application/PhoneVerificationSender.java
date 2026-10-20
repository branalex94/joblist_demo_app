package co.brandon.bolsatrabajo.auth.application;

public interface PhoneVerificationSender {
    void send(String phone, String code);
}
