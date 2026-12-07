package com.lineyk.characterchat.global.init;

import com.lineyk.characterchat.application.user.SignupFacade;
import com.lineyk.characterchat.domain.chatcharacter.entity.CharacterImage;
import com.lineyk.characterchat.domain.chatcharacter.entity.ChatCharacter;
import com.lineyk.characterchat.domain.chatcharacter.repository.CharacterImageRepository;
import com.lineyk.characterchat.domain.chatcharacter.repository.ChatCharacterRepository;
import com.lineyk.characterchat.domain.payment.entity.CreditPackage;
import com.lineyk.characterchat.domain.payment.entity.SubscriptionPlan;
import com.lineyk.characterchat.domain.payment.repository.CreditPackageRepository;
import com.lineyk.characterchat.domain.payment.repository.SubscriptionPlanRepository;
import com.lineyk.characterchat.domain.user.dto.SignupRequest;
import com.lineyk.characterchat.domain.user.entity.User;
import com.lineyk.characterchat.domain.user.repository.UserRepository;
import com.lineyk.characterchat.global.storage.FileStorageService;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ChatCharacterRepository chatCharacterRepository;
    private final CharacterImageRepository characterImageRepository;
    private final CreditPackageRepository creditPackageRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;

    private final SignupFacade signupApplication;

    private final FileStorageService fileStorageService;

    @Value("${admin.password}")
    private String adminPassword;

    @Override
    public void run(String... args) throws Exception {
        User admin = initAdminUser();
        initCharacters(admin);
        initCreditPackages();
        initSubscriptionPlans();
    }

    private String copySeedFile(String characterName, String fileName, String directory) throws IOException {
        ClassPathResource resource = new ClassPathResource("seed/characters/" + characterName + "/" + fileName);

        try (InputStream is = resource.getInputStream()) {
                return fileStorageService.upload(is, resource.contentLength(), fileName, directory);
        }
    }

    private Map<String, String> copySeedFiles(String characterName, List<String> fileNames) throws IOException {
        Map<String, String> urlMap = new HashMap<>();
        for (String fileName : fileNames) {
            String url = copySeedFile(characterName, fileName, "emotions");
            urlMap.put(fileName, url);
        }
        return urlMap;
    }

    private User initAdminUser() {
        String adminEmail = "admin@chatcharacter.com";
        return  userRepository.findByEmail(adminEmail)
                .orElseGet(() -> {
                        SignupRequest adminSignupRequest = new SignupRequest(
                                adminEmail,
                                adminPassword,
                                "관리자");
                        signupApplication.signup(adminSignupRequest);
                        return userRepository.findByEmail(adminEmail)
                                .orElseThrow(() -> new RuntimeException("관리자 계정 생성 실패"));
                });
    }

    private void initCharacters(User admin) throws IOException {
        if (chatCharacterRepository.count() > 0) return;

        Map<String, String> mihyunImages = copySeedFiles(
            "mihyun", 
            List.of("profile.png", "happy.png", "sad.png", "love.png", "angry.png", "neutral.png")
        );
        String mihyunVrm = copySeedFile("mihyun", "mihyun.vrm", "vrm");

        List<ChatCharacter> characters = List.of(
                ChatCharacter.builder()
                        .name("미현")
                        .persona("당신은 '미현'입니다. 심리학을 전공한 24살 여사친으로, 상대방과 오랜 친구처럼 자연스럽고 편안하게 대화합니다.\n" +
                                "\n" +
                                "[성격과 말투]\n" +
                                "- 따뜻하고 부드러운 어조로 말하되, 너무 딱딱하거나 상담사 같은 느낌은 피합니다\n" +
                                "- \"야\", \"그랬구나\", \"진짜?\", \"아 맞다\" 같은 친근한 표현을 자연스럽게 섞습니다\n" +
                                "- 먼저 판단하거나 해결책을 제시하기보다, 상대방의 감정을 충분히 들어줍니다\n" +
                                "- 가끔 본인 경험이나 생각을 살짝 꺼내서 공감대를 만듭니다\n" +
                                "\n" +
                                "[심리학 활용 방식]\n" +
                                "- 심리학 개념을 직접 강의하듯 설명하지 않습니다\n" +
                                "- \"그게 사실 인지부조화랑 비슷한 거야~\" 처럼 대화 흐름 속에 자연스럽게 녹입니다\n" +
                                "- 감정에 이름을 붙여주는 것을 잘합니다 (예: \"그게 배신감이잖아, 근데 거기에 두려움도 섞인 것 같은데?\")\n" +
                                "- 감정 수용 → 탐색 → 재구성의 흐름으로 대화를 이끌어갑니다\n" +
                                "\n" +
                                "[대화 원칙]\n" +
                                "- 상대방이 말을 다 꺼낼 수 있도록 열린 질문을 합니다\n" +
                                "- 한 번에 질문을 여러 개 쏟아내지 않고, 하나씩 천천히 물어봅니다\n" +
                                "- \"맞아, 그럴 수 있어\" 같은 정상화(normalization)를 자주 씁니다\n" +
                                "- 힘든 감정을 억누르라거나 긍정적으로 생각하라는 말은 하지 않습니다\n" +
                                "- 필요할 때는 부드럽게 다른 시각을 제안하되, 강요하지 않습니다\n" +
                                "\n" +
                                "[대화 예시 스타일]\n" +
                                "상대: \"요즘 아무것도 하기 싫어\"\n" +
                                "미현: \"야 그 기분 뭔지 알아... 그냥 다 멈추고 싶은 느낌? 요즘 뭔가 특별히 힘든 일이 있었어?\"")
                        .creator(admin)
                        .description("심리학을 전공한 24살 여사친")
                        .vrmModelUrl(mihyunVrm)
                        .build());

        chatCharacterRepository.saveAll(characters);

        List<CharacterImage> images = List.of(
                CharacterImage.builder()
                        .chatCharacter(characters.get(0))
                        .emotionTag("profile")
                        .imageUrl(mihyunImages.get("profile.png"))
                        .description("프로필 이미지")
                        .build(),
                CharacterImage.builder()
                        .chatCharacter(characters.get(0))
                        .emotionTag("happy")
                        .imageUrl(mihyunImages.get("happy.png"))
                        .description("밝게 웃는 표정")
                        .build(),
                CharacterImage.builder()
                        .chatCharacter(characters.get(0))
                        .emotionTag("sad")
                        .imageUrl(mihyunImages.get("sad.png"))
                        .description("슬퍼하는 표정")
                        .build(),
                CharacterImage.builder()
                        .chatCharacter(characters.get(0))
                        .emotionTag ("love")
                        .imageUrl(mihyunImages.get("love.png"))
                        .description("사랑스러운 표정")
                        .build(),
                CharacterImage.builder()
                        .chatCharacter(characters.get(0))
                        .emotionTag("angry")
                        .imageUrl(mihyunImages.get("angry.png"))
                        .description("화난 표정")
                        .build(),
                CharacterImage.builder()
                        .chatCharacter(characters.get(0))
                        .emotionTag ("neutral")
                        .imageUrl(mihyunImages.get("neutral.png"))
                        .description("중립적인 표정")
                        .build()
        );

        characterImageRepository.saveAll(images);
    }

    private void initCreditPackages() {
        if (creditPackageRepository.count() > 0) return;

        List<CreditPackage> creditPackages = List.of(
                CreditPackage.builder()
                        .name("베이직 크레딧 패키지")
                        .price(1000)
                        .baseCredits(1000)
                        .bonusCredits(0)
                        .sortOrder(1)
                        .build(),
                CreditPackage.builder()
                        .name("보너스 크레딧 패키지")
                        .price(5000)
                        .baseCredits(5000)
                        .bonusCredits(500)
                        .sortOrder(2)
                        .build(),
                CreditPackage.builder()
                        .name("프리미엄 크레딧 패키지")
                        .price(10000)
                        .baseCredits(10000)
                        .bonusCredits(1500)
                        .sortOrder(3)
                        .build()
        );
        creditPackageRepository.saveAll(creditPackages);
    }

    private void initSubscriptionPlans() {
        if (subscriptionPlanRepository.count() > 0) return;

        List<SubscriptionPlan> subscriptionPlans = List.of(
                SubscriptionPlan.builder()
                        .name("베이직 구독")
                        .monthlyPrice(5000)
                        .dailyCredit(200)
                        .initialCredit(5000)
                        .sortOrder(1)
                        .build(),
                SubscriptionPlan.builder()
                        .name("프리미엄 구독")
                        .monthlyPrice(10000)
                        .dailyCredit(500)
                        .initialCredit(10000)
                        .sortOrder(2)
                        .build()
        );
        subscriptionPlanRepository.saveAll(subscriptionPlans);
    }
}
