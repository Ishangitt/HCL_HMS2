import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class Hcl {
    private static final Scanner SCANNER = new Scanner(System.in);
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private record Doctor(int id, String name, String specialization, int fee) {
    }

    private record Patient(int id, String name) {
    }

    private enum Status {
        BOOKED,
        CANCELLED
    }

    private record Appointment(int id, String patientName, String doctorName,
                               LocalDate date, LocalTime time, int fee, Status status) {
    }

    private sealed interface Feedback permits SuccessFeedback, ErrorFeedback {
    }

    private record SuccessFeedback(String message) implements Feedback {
    }

    private record ErrorFeedback(String message) implements Feedback {
    }

    private static final List<Doctor> DOCTORS = List.of(
            new Doctor(101, "Dr. Amit", "Cardiologist", 800),
            new Doctor(102, "Dr. Priya", "Dermatologist", 600),
            new Doctor(103, "Dr. Rahul", "Neurologist", 1000),
            new Doctor(104, "Dr. Neha", "Dentist", 500),
            new Doctor(105, "Dr. Karan", "Orthopedic", 700)
    );

    private static final Map<Integer, Patient> PATIENTS = Map.of(
            201, new Patient(201, "Rahul"),
            202, new Patient(202, "Priya"),
            203, new Patient(203, "Amit"),
            204, new Patient(204, "Sneha"),
            205, new Patient(205, "Karan")
    );

    private static final List<Appointment> APPOINTMENTS = new ArrayList<>();
    private static int nextAppointmentId = 5001;

    public static void main(String[] args) {
        run();
    }

    private static void run() {
        while (true) {
            printMenu();
            int choice = readInt("Enter Your Choice: ");

            switch (choice) {
                case 1 -> displayAllDoctors();
                case 2 -> searchDoctorBySpecialization();
                case 3 -> searchPatientById();
                case 4 -> bookAppointment();
                case 5 -> displayAllAppointments();
                case 6 -> searchAppointmentById();
                case 7 -> cancelAppointment();
                case 8 -> displayTodaysAppointments();
                case 9 -> generateHospitalReport();
                case 10 -> generateAsyncReport();
                case 11 -> {
                    System.out.println("Thank you for using Hospital Appointment Management.");
                    return;
                }
                default -> printFeedback(new ErrorFeedback("Invalid choice."));
            }
        }
    }

    private static void printMenu() {
        System.out.print("""

                =====================================
                HOSPITAL APPOINTMENT MANAGEMENT
                =====================================

                1. Display All Doctors
                2. Search Doctor By Specialization
                3. Search Patient By ID
                4. Book Appointment
                5. Display All Appointments
                6. Search Appointment By ID
                7. Cancel Appointment
                8. Display Today's Appointments
                9. Generate Hospital Report
                10. Generate Async Report
                11. Exit

                """);
    }

    private static void displayAllDoctors() {
        System.out.println("\n========== ALL DOCTORS ==========");
        DOCTORS.forEach(Hcl::printDoctor);

        System.out.println("\nDoctors with consultation fee above Rs.600:");
        Predicate<Doctor> above600 = doctor -> doctor.fee() > 600;
        DOCTORS.stream().filter(above600).forEach(Hcl::printDoctor);

        System.out.println("\nDoctors sorted by consultation fee:");
        DOCTORS.stream()
                .sorted((first, second) -> Integer.compare(first.fee(), second.fee()))
                .forEach(Hcl::printDoctor);
    }

    private static void searchDoctorBySpecialization() {
        System.out.print("Enter Specialization: ");
        String specialization = SCANNER.nextLine().strip();
        if (specialization.isBlank()) {
            printFeedback(new ErrorFeedback("Specialization cannot be blank."));
            return;
        }

        List<Doctor> matches = DOCTORS.stream()
                .filter(doctor -> doctor.specialization()
                        .equalsIgnoreCase(specialization))
                .toList();

        if (matches.isEmpty()) {
            printFeedback(new ErrorFeedback("No doctor found for this specialization."));
        } else {
            matches.forEach(Hcl::printDoctor);
        }
    }

    private static void searchPatientById() {
        int patientId = readInt("Enter Patient ID: ");
        findPatient(patientId).ifPresentOrElse(
                patient -> printFeedback(new SuccessFeedback(
                        "Patient ID : " + patient.id()
                                + "\nPatient Name : " + patient.name())),
                () -> printFeedback(new ErrorFeedback("Invalid patient ID."))
        );
    }

    private static void bookAppointment() {
        System.out.println("\n========== BOOK APPOINTMENT ==========");
        int patientId = readInt("Enter Patient ID: ");
        int doctorId = readInt("Enter Doctor ID: ");

        Optional<Patient> patientOptional = findPatient(patientId);
        Optional<Doctor> doctorOptional = findDoctor(doctorId);

        if (patientOptional.isEmpty()) {
            printFeedback(new ErrorFeedback("Invalid patient ID."));
            return;
        }
        if (doctorOptional.isEmpty()) {
            printFeedback(new ErrorFeedback("Invalid doctor ID."));
            return;
        }

        Optional<LocalDate> dateOptional = readDate("Enter Date (yyyy-MM-dd): ");
        if (dateOptional.isEmpty()) {
            return;
        }

        Optional<LocalTime> timeOptional = readTime("Enter Time (HH:mm): ");
        if (timeOptional.isEmpty()) {
            return;
        }

        LocalDate date = dateOptional.orElseThrow();
        LocalTime time = timeOptional.orElseThrow();
        boolean duplicate = APPOINTMENTS.stream().anyMatch(appointment ->
                appointment.status() == Status.BOOKED
                        && appointment.doctorName().equals(doctorOptional.orElseThrow().name())
                        && appointment.date().equals(date)
                        && appointment.time().equals(time));

        if (duplicate) {
            printFeedback(new ErrorFeedback(
                    "This doctor already has a booked appointment at the selected date and time."));
            return;
        }

        Patient patient = patientOptional.orElseThrow();
        Doctor doctor = doctorOptional.orElseThrow();
        Appointment appointment = new Appointment(
                nextAppointmentId++, patient.name(), doctor.name(),
                date, time, doctor.fee(), Status.BOOKED);
        APPOINTMENTS.add(appointment);

        System.out.println("\n========== CONFIRMATION ==========");
        printAppointment(appointment);
        printFeedback(new SuccessFeedback("Appointment booked successfully!"));
    }

    private static void displayAllAppointments() {
        System.out.println("\n========== ALL APPOINTMENTS ==========");
        if (APPOINTMENTS.isEmpty()) {
            printFeedback(new ErrorFeedback("No appointments found."));
            return;
        }
        APPOINTMENTS.forEach(Hcl::printAppointment);
    }

    private static void searchAppointmentById() {
        int appointmentId = readInt("Enter Appointment ID: ");
        APPOINTMENTS.stream()
                .filter(appointment -> appointment.id() == appointmentId)
                .findFirst()
                .ifPresentOrElse(Hcl::printAppointment,
                        () -> printFeedback(new ErrorFeedback("Invalid appointment ID.")));
    }

    private static void cancelAppointment() {
        int appointmentId = readInt("Enter Appointment ID: ");
        Optional<Appointment> existing = APPOINTMENTS.stream()
                .filter(appointment -> appointment.id() == appointmentId)
                .findFirst();

        if (existing.isEmpty()) {
            printFeedback(new ErrorFeedback("Invalid appointment ID."));
            return;
        }

        Appointment appointment = existing.orElseThrow();
        if (appointment.status() == Status.CANCELLED) {
            printFeedback(new ErrorFeedback("Appointment is already cancelled."));
            return;
        }

        int index = APPOINTMENTS.indexOf(appointment);
        APPOINTMENTS.set(index, new Appointment(
                appointment.id(), appointment.patientName(), appointment.doctorName(),
                appointment.date(), appointment.time(), appointment.fee(), Status.CANCELLED));
        printFeedback(new SuccessFeedback("Appointment cancelled successfully."));
    }

    private static void displayTodaysAppointments() {
        LocalDate today = LocalDate.now();
        System.out.println("\n========== TODAY'S APPOINTMENTS ==========");
        List<Appointment> todaysAppointments = APPOINTMENTS.stream()
                .filter(appointment -> appointment.date().equals(today))
                .toList();

        if (todaysAppointments.isEmpty()) {
            printFeedback(new ErrorFeedback("No appointments scheduled for today."));
        } else {
            todaysAppointments.forEach(Hcl::printAppointment);
        }
    }

    private static void generateHospitalReport() {
        long total = APPOINTMENTS.size();
        long booked = APPOINTMENTS.stream()
                .filter(appointment -> appointment.status() == Status.BOOKED)
                .count();
        long cancelled = APPOINTMENTS.stream()
                .filter(appointment -> appointment.status() == Status.CANCELLED)
                .count();
        int revenue = APPOINTMENTS.stream()
                .filter(appointment -> appointment.status() == Status.BOOKED)
                .mapToInt(Appointment::fee)
                .sum();

        Map<String, Long> doctorCounts = APPOINTMENTS.stream()
                .collect(Collectors.groupingBy(Appointment::doctorName, Collectors.counting()));

        String doctorWise = doctorCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(entry -> entry.getKey() + " : " + entry.getValue())
                .collect(Collectors.joining("\n"));

        String report = """
                
                ========== HOSPITAL REPORT ==========

                Total Appointments : %d
                Booked Appointments : %d
                Cancelled : %d

                Total Revenue : Rs.%d

                Doctor Wise Appointments:

                %s

                Report Generated Successfully!
                """.formatted(total, booked, cancelled, revenue,
                doctorWise.isBlank() ? "No appointments found." : doctorWise);

        System.out.print(report);
        identifyMostBookedDoctor(doctorCounts)
                .ifPresent(doctor -> System.out.println("Highest Appointments : " + doctor));
    }

    private static void generateAsyncReport() {
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Callable<Long> appointmentStats = () -> APPOINTMENTS.stream()
                .filter(appointment -> appointment.status() == Status.BOOKED)
                .count();

        Callable<Integer> revenueTask = () -> APPOINTMENTS.stream()
                .filter(appointment -> appointment.status() == Status.BOOKED)
                .mapToInt(Appointment::fee)
                .sum();

        try {
            Future<Long> bookedFuture = executor.submit(appointmentStats);
            Future<Integer> revenueFuture = executor.submit(revenueTask);

            CompletableFuture<Void> asyncReport = CompletableFuture
                    .supplyAsync(() -> {
                        try {
                            return List.of(bookedFuture.get(), revenueFuture.get());
                        } catch (Exception exception) {
                            throw new RuntimeException(exception);
                        }
                    }, executor)
                    .thenApply(stats -> """
                            
                            ========== ASYNC HOSPITAL REPORT ==========
                            Booked Appointments : %d
                            Total Revenue : Rs.%d
                            """.formatted(stats.get(0), stats.get(1)))
                    .thenAccept(report -> {
                        System.out.print(report);
                        System.out.println("Async Report Generated Successfully!");
                    });

            asyncReport.join();
        } catch (Exception exception) {
            printFeedback(new ErrorFeedback("Unable to generate async report."));
        } finally {
            executor.shutdown();
        }
    }

    private static Optional<String> identifyMostBookedDoctor(Map<String, Long> doctorCounts) {
        Function<Map<String, Long>, Optional<String>> findHighest =
                counts -> counts.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey);
        return findHighest.apply(doctorCounts);
    }

    private static Optional<Patient> findPatient(int id) {
        return Optional.ofNullable(PATIENTS.get(id));
    }

    private static Optional<Doctor> findDoctor(int id) {
        return DOCTORS.stream()
                .filter(doctor -> doctor.id() == id)
                .findFirst();
    }

    private static Optional<LocalDate> readDate(String prompt) {
        System.out.print(prompt);
        String input = SCANNER.nextLine().strip();
        try {
            return Optional.of(LocalDate.parse(input));
        } catch (DateTimeParseException exception) {
            printFeedback(new ErrorFeedback("Invalid date. Use yyyy-MM-dd format."));
            return Optional.empty();
        }
    }

    private static Optional<LocalTime> readTime(String prompt) {
        System.out.print(prompt);
        String input = SCANNER.nextLine().strip();
        try {
            return Optional.of(LocalTime.parse(input));
        } catch (DateTimeParseException exception) {
            printFeedback(new ErrorFeedback("Invalid time. Use HH:mm format."));
            return Optional.empty();
        }
    }

    private static int readInt(String prompt) {
        System.out.print(prompt);
        String input = SCANNER.nextLine().strip();
        try {
            return Integer.parseInt(input);
        } catch (NumberFormatException exception) {
            printFeedback(new ErrorFeedback("Please enter a valid number."));
            return -1;
        }
    }

    private static void printDoctor(Doctor doctor) {
        System.out.printf("ID: %d | Name: %s | Specialization: %s | Fee: Rs.%d%n",
                doctor.id(), doctor.name(), doctor.specialization(), doctor.fee());
    }

    private static void printAppointment(Appointment appointment) {
        String status = switch (appointment.status()) {
            case BOOKED -> "BOOKED";
            case CANCELLED -> "CANCELLED";
        };

        System.out.printf("""
                        Appointment ID : %d
                        Patient Name : %s
                        Doctor Name : %s
                        Appointment : %s
                        Time : %s
                        Consultation Fee: Rs.%d
                        Status : %s
                        
                        """,
                appointment.id(), appointment.patientName(), appointment.doctorName(),
                appointment.date().format(DATE_FORMAT),
                appointment.time().format(TIME_FORMAT),
                appointment.fee(), status);
    }

    private static void printFeedback(Feedback feedback) {
        if (feedback instanceof SuccessFeedback success) {
            Consumer<String> successConsumer = message ->
                    System.out.println(message);
            successConsumer.accept(success.message());
        } else if (feedback instanceof ErrorFeedback error) {
            Consumer<String> errorConsumer = message ->
                    System.out.println("Error: " + message);
            errorConsumer.accept(error.message());
        }
    }

    private static String statusLabel(Status status) {
        Supplier<String> label = () -> switch (status) {
            case BOOKED -> "BOOKED";
            case CANCELLED -> "CANCELLED";
        };
        return label.get();
    }
}
