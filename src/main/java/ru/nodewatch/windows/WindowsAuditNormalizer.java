package ru.nodewatch.windows;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.springframework.stereotype.Component;
import org.xml.sax.InputSource;
import org.xml.sax.helpers.DefaultHandler;
import ru.nodewatch.dto.*;
import static ru.nodewatch.dto.AuditEventMessage.Category.*;

/** Отбор документированных полей XML; произвольные Message/CommandLine/значения реестра не сохраняются. */
@Component
public class WindowsAuditNormalizer {
    private static final String NS = "http://schemas.microsoft.com/win/2004/08/events/event";
    private static final String SECURITY = "Microsoft-Windows-Security-Auditing";
    private static final Set<String> FIELDS = Set.of("SubjectUserName", "SubjectDomainName", "SubjectUserSid",
            "SubjectLogonId", "TargetUserName", "TargetDomainName", "TargetUserSid", "TargetLogonId",
            "MemberSid", "TargetSid", "ObjectValueName", "LogonType", "IpAddress", "IpPort", "Status", "SubStatus", "ObjectName",
            "ObjectType", "AccessMask", "ShareName", "RelativeTargetName", "NewProcessName", "ProcessName",
            "ProcessId", "NewProcessId", "ServiceName", "DeviceId", "DeviceDescription", "ClassId", "ClassName",
            "TaskName", "RuleId", "RuleName");

    public String fingerprint(String xml) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(xml.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    public WindowsAuditRecord normalize(String xml, String channel, UUID epoch, Instant received,
            List<String> selectedFiles) {
        try {
            if (xml == null || xml.getBytes(StandardCharsets.UTF_8).length > 256 * 1024) {
                throw new IllegalArgumentException("Audit XML size exceeded");
            }
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            Element root = builder.parse(new InputSource(new StringReader(xml))).getDocumentElement();
            if (!"Event".equals(root.getLocalName()) || !NS.equals(root.getNamespaceURI())) throw new IllegalArgumentException();
            Element system = child(root, "System");
            String sourceChannel = text(system, "Channel");
            if (!channel.equals(sourceChannel)) throw new IllegalArgumentException();
            String provider = child(system, "Provider").getAttribute("Name");
            int eventId = Integer.parseInt(text(system, "EventID"));
            long record = Long.parseLong(text(system, "EventRecordID"));
            if (record < 1) throw new IllegalArgumentException();
            Instant occurred = Instant.parse(child(system, "TimeCreated").getAttribute("SystemTime")).truncatedTo(ChronoUnit.MICROS);
            var details = new LinkedHashMap<String, String>();
            Element data = optionalChild(root, "EventData");
            if (data != null) {
                for (var item = data.getFirstChild(); item != null; item = item.getNextSibling()) {
                    if (item instanceof Element value && NS.equals(value.getNamespaceURI()) && "Data".equals(value.getLocalName())) {
                        String name = value.getAttribute("Name");
                        if (FIELDS.contains(name)) {
                            String content = known(value.getTextContent());
                            if (content != null && content.length() > 8192) throw new IllegalArgumentException();
                            if (details.containsKey(name)) throw new IllegalArgumentException();
                            details.put(name, content);
                        }
                    }
                }
            }
            var category = category(channel, provider, eventId, details, selectedFiles);
            if (category == null) return new WindowsAuditRecord(record, fingerprint(xml), null);
            String target = qualified(details.get("TargetDomainName"), details.get("TargetUserName"));
            String subject = qualified(details.get("SubjectDomainName"), details.get("SubjectUserName"));
            details.put("targetAccount", target);
            details.put("subjectAccount", subject);
            // Subject в Logon — сообщившая учётная запись, а не доказанный инициатор удалённого входа.
            String actor = category == AUTHENTICATION || category == REMOTE_CONNECTION || category == DEVICE_CONNECTION ? null : subject;
            String object = first(details, "ObjectName", "ShareName", "TaskName", "ServiceName", "DeviceId", "NewProcessName", "ProcessName");
            if (object == null) object = target;
            AuditEventMessage.Outcome outcome = AuditEventMessage.Outcome.UNKNOWN;
            if (eventId == 4625 && SECURITY.equals(provider)) outcome = AuditEventMessage.Outcome.FAILURE;
            else {
                String keywords = text(system, "Keywords");
                if (keywords != null && keywords.matches("0[xX][0-9a-fA-F]+")) {
                    var bits = new java.math.BigInteger(keywords.substring(2), 16);
                    if (bits.testBit(52)) outcome = AuditEventMessage.Outcome.FAILURE;
                    else if (bits.testBit(53)) outcome = AuditEventMessage.Outcome.SUCCESS;
                }
            }
            String identity = channel + "\0" + epoch + "\0" + record + "\0" + fingerprint(xml);
            UUID id = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
            return new WindowsAuditRecord(record, fingerprint(xml), new AuditEventMessage(id, occurred, received.truncatedTo(ChronoUnit.MICROS), category,
                    actor, "WINDOWS_EVENT_" + eventId, object, outcome,
                    new AuditEventSource(provider, channel, eventId, Long.toString(record)), details,
                    known(text(system, "Computer"))));
        } catch (Exception exception) {
            // Сообщение XML-парсера может включать исходный текст или URI; не передаём его наружу.
            throw new IllegalArgumentException("Invalid Windows audit XML");
        }
    }

    private AuditEventMessage.Category category(String channel, String provider, int id,
            Map<String, String> fields, List<String> files) {
        if ("Security".equals(channel) && SECURITY.equals(provider)) {
            return switch (id) {
                case 4624 -> "10".equals(fields.get("LogonType")) ? REMOTE_CONNECTION : AUTHENTICATION;
                case 4625, 4634, 4647 -> AUTHENTICATION;
                case 4688, 4689 -> COMMAND;
                case 4656, 4663 -> files.stream().anyMatch(f -> path(f).equals(path(fields.get("ObjectName"))))
                        ? CONFIGURATION_FILE : RESOURCE_ACCESS;
                case 5140, 5145 -> RESOURCE_ACCESS;
                case 4657, 4660, 4670 -> FILE_REGISTRY_PERMISSIONS;
                case 4720, 4722, 4725, 4726, 4740, 4767 -> ACCOUNT;
                case 4732, 4733, 4672 -> GROUP_PRIVILEGES;
                case 4697 -> SERVICE;
                case 4698, 4699, 4702 -> SCHEDULER_AUTORUN;
                case 4719 -> AUDIT;
                case 4946, 4947, 4948, 5025, 5156, 5157 -> NETWORK_FIREWALL;
                case 6416 -> DEVICE_CONNECTION;
                default -> null;
            };
        }
        if ("Security".equals(channel) && "Microsoft-Windows-Eventlog".equalsIgnoreCase(provider) && id == 1102) return AUDIT;
        if ("System".equals(channel) && "Service Control Manager".equals(provider)
                && Set.of(7036, 7040, 7045).contains(id)) return SERVICE;
        if ("Application".equals(channel) && "MsiInstaller".equals(provider)
                && Set.of(11707, 11724).contains(id)) return SOFTWARE;
        return null;
    }
    private String path(String value) { return value == null ? "" : value.replace('/', '\\').toLowerCase(Locale.ROOT); }
    private String known(String value) { return value == null || value.isBlank() || "-".equals(value.strip()) ? null : value.strip(); }
    private String qualified(String domain, String user) {
        return known(domain) == null || known(user) == null ? null : domain.strip() + "\\" + user.strip();
    }
    private String first(Map<String, String> fields, String... names) {
        for (String name : names) if (fields.get(name) != null) return fields.get(name);
        return null;
    }
    private String text(Element parent, String name) {
        Element found = optionalChild(parent, name);
        return found == null ? null : found.getTextContent();
    }
    private Element child(Element parent, String name) {
        Element found = optionalChild(parent, name);
        if (found == null) throw new IllegalArgumentException();
        return found;
    }
    private Element optionalChild(Element parent, String name) {
        Element result = null;
        for (var node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && NS.equals(element.getNamespaceURI()) && name.equals(element.getLocalName())) {
                if (result != null) throw new IllegalArgumentException();
                result = element;
            }
        }
        return result;
    }
}
