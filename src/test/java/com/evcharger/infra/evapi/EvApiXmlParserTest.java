package com.evcharger.infra.evapi;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvApiXmlParserTest {

    private EvApiXmlParser parser;

    @BeforeEach
    void setUp() {
        parser = new EvApiXmlParser();
    }

    @Test
    @DisplayName("getChargerStatus 다건 XML을 파싱하면 헤더 메타정보와 서울특별시 충전기 상태 목록이 정확히 매핑된다")
    void parseChargerStatus_multipleItems() {

        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <response>
                    <header>
                        <resultCode>00</resultCode>
                        <resultMsg>NORMAL SERVICE.</resultMsg>
                        <totalCount>2</totalCount>
                        <pageNo>1</pageNo>
                        <numOfRows>9999</numOfRows>
                    </header>
                    <body>
                        <items>
                            <item>
                                <busiId>ME</busiId>
                                <statId>ME110001</statId>
                                <chgerId>01</chgerId>
                                <stat>2</stat>
                                <statUpdDt>20261228143000</statUpdDt>
                                <lastTsdt>20261228120000</lastTsdt>
                                <lastTedt>20261228131500</lastTedt>
                                <nowTsdt></nowTsdt>
                            </item>
                            <item>
                                <busiId>ME</busiId>
                                <statId>ME110001</statId>
                                <chgerId>02</chgerId>
                                <stat>3</stat>
                                <statUpdDt>20261228143210</statUpdDt>
                                <lastTsdt>20261228100000</lastTsdt>
                                <lastTedt>20261228110000</lastTedt>
                                <nowTsdt>20261228143200</nowTsdt>
                            </item>
                        </items>
                    </body>
                </response>
                """;

        EvApiResponse<ChargerStatusItem> response = parser.parseChargerStatus(xml);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getResultCode()).isEqualTo("00");
        assertThat(response.getResultMsg()).isEqualTo("NORMAL SERVICE.");
        assertThat(response.getTotalCount()).isEqualTo(2);
        assertThat(response.getPageNo()).isEqualTo(1);
        assertThat(response.getNumOfRows()).isEqualTo(9999);
        assertThat(response.getItemList()).hasSize(2);

        ChargerStatusItem waitingItem = response.getItemList().get(0);
        assertThat(waitingItem.getBusiId()).isEqualTo("ME");
        assertThat(waitingItem.getStatId()).isEqualTo("ME110001");
        assertThat(waitingItem.getChgerId()).isEqualTo("01");
        assertThat(waitingItem.getStatCode()).isEqualTo(2);
        assertThat(EvApiDateTimeParser.parse(waitingItem.getStatUpdDt()))
                .isEqualTo(LocalDateTime.of(2026, 12, 28, 14, 30, 0));
        assertThat(EvApiDateTimeParser.parse(waitingItem.getLastTsdt()))
                .isEqualTo(LocalDateTime.of(2026, 12, 28, 12, 0, 0));
        assertThat(EvApiDateTimeParser.parse(waitingItem.getLastTedt()))
                .isEqualTo(LocalDateTime.of(2026, 12, 28, 13, 15, 0));

        assertThat(EvApiDateTimeParser.parse(waitingItem.getNowTsdt())).isNull();

        ChargerStatusItem chargingItem = response.getItemList().get(1);
        assertThat(chargingItem.getChgerId()).isEqualTo("02");
        assertThat(chargingItem.getStatCode()).isEqualTo(3);
        assertThat(EvApiDateTimeParser.parse(chargingItem.getNowTsdt()))
                .isEqualTo(LocalDateTime.of(2026, 12, 28, 14, 32, 0));
    }

    @Test
    @DisplayName("충전 중이 아닐 때 내려오는 빈 <nowTsdt></nowTsdt> 및 <nowTsdt/> 태그는 예외 없이 null로 처리된다")
    void parseChargerStatus_emptyNowTsdt_returnsNull() {

        String xml = """
                <response>
                    <header>
                        <resultCode>00</resultCode>
                        <resultMsg>NORMAL SERVICE.</resultMsg>
                        <totalCount>2</totalCount>
                        <pageNo>1</pageNo>
                        <numOfRows>10</numOfRows>
                    </header>
                    <body>
                        <items>
                            <item>
                                <statId>ME110002</statId>
                                <chgerId>01</chgerId>
                                <stat>2</stat>
                                <statUpdDt>20261228150000</statUpdDt>
                                <nowTsdt></nowTsdt>
                            </item>
                            <item>
                                <statId>ME110002</statId>
                                <chgerId>02</chgerId>
                                <stat>2</stat>
                                <statUpdDt>20261228150100</statUpdDt>
                                <nowTsdt/>
                            </item>
                        </items>
                    </body>
                </response>
                """;

        EvApiResponse<ChargerStatusItem> response = parser.parseChargerStatus(xml);

        assertThat(response.getItemList()).hasSize(2);
        assertThat(EvApiDateTimeParser.parse(response.getItemList().get(0).getNowTsdt())).isNull();
        assertThat(EvApiDateTimeParser.parse(response.getItemList().get(1).getNowTsdt())).isNull();
    }

    @Test
    @DisplayName("getChargerStatus 응답에 <item>이 단 1건만 있어도 List<ChargerStatusItem>으로 정상 래핑된다")
    void parseChargerStatus_singleItem_wrappedAsList() {

        String xml = """
                <response>
                    <header>
                        <resultCode>00</resultCode>
                        <resultMsg>NORMAL SERVICE.</resultMsg>
                        <totalCount>1</totalCount>
                        <pageNo>1</pageNo>
                        <numOfRows>10</numOfRows>
                    </header>
                    <body>
                        <items>
                            <item>
                                <busiId>KP</busiId>
                                <statId>KP110010</statId>
                                <chgerId>01</chgerId>
                                <stat>4</stat>
                                <statUpdDt>20261228151000</statUpdDt>
                                <nowTsdt></nowTsdt>
                            </item>
                        </items>
                    </body>
                </response>
                """;

        EvApiResponse<ChargerStatusItem> response = parser.parseChargerStatus(xml);

        assertThat(response.getTotalCount()).isEqualTo(1);
        assertThat(response.getItemList()).hasSize(1);
        assertThat(response.getItemList().get(0).getStatId()).isEqualTo("KP110010");
        assertThat(response.getItemList().get(0).getStatCode()).isEqualTo(4);
    }

    @ParameterizedTest
    @ValueSource(strings = {"<items/>", "<items></items>", "<items>\n</items>"})
    @DisplayName("조회 건수가 0건일 때 <items/>, <items></items>, <items>\\n</items> 모두 예외 없이 빈 리스트로 파싱된다")
    void parseChargerStatus_emptyItemsVariants_returnsEmptyList(String itemsTag) {

        String xml = """
                <response>
                    <header>
                        <resultCode>00</resultCode>
                        <resultMsg>NORMAL SERVICE.</resultMsg>
                        <totalCount>0</totalCount>
                        <pageNo>1</pageNo>
                        <numOfRows>9999</numOfRows>
                    </header>
                    <body>
                        %s
                    </body>
                </response>
                """.formatted(itemsTag);

        EvApiResponse<ChargerStatusItem> response = parser.parseChargerStatus(xml);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getTotalCount()).isZero();
        assertThat(response.getItemList()).isNotNull().isEmpty();
    }

    @Test
    @DisplayName("getChargerInfo XML 파싱 시 서울특별시(zcode=11, 강남구 11680) 충전소·충전기 메타정보와 빈 <output>을 안전하게 처리한다")
    void parseChargerInfo_seoulStationAndBlankOutput() {

        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <response>
                    <header>
                        <resultCode>00</resultCode>
                        <resultMsg>NORMAL SERVICE.</resultMsg>
                        <totalCount>2</totalCount>
                        <pageNo>1</pageNo>
                        <numOfRows>9999</numOfRows>
                    </header>
                    <body>
                        <items>
                            <item>
                                <statNm>테헤란로 공영주차장 충전소</statNm>
                                <statId>ME110001</statId>
                                <chgerId>01</chgerId>
                                <chgerType>06</chgerType>
                                <addr>서울특별시 강남구 테헤란로 123</addr>
                                <lat>37.4980950</lat>
                                <lng>127.0276100</lng>
                                <useTime>24시간 이용가능</useTime>
                                <busiId>ME</busiId>
                                <stat>2</stat>
                                <statUpdDt>20261228030000</statUpdDt>
                                <lastTsdt>20261228010000</lastTsdt>
                                <lastTedt>20261228020000</lastTedt>
                                <nowTsdt></nowTsdt>
                                <output>100</output>
                                <method>단독</method>
                                <zcode>11</zcode>
                                <zscode>11680</zscode>
                                <kind>B0</kind>
                                <kindDetail>B001</kindDetail>
                                <parkingFree>Y</parkingFree>
                                <unknownFutureField>ignored</unknownFutureField>
                            </item>
                            <item>
                                <statNm>강남역 환승주차장</statNm>
                                <statId>ME110002</statId>
                                <chgerId>01</chgerId>
                                <chgerType>02</chgerType>
                                <addr>서울특별시 서초구 강남대로 390</addr>
                                <lat>37.4971750</lat>
                                <lng>127.0279260</lng>
                                <useTime>24시간 이용가능</useTime>
                                <busiId>ME</busiId>
                                <stat>2</stat>
                                <statUpdDt>20261228030000</statUpdDt>
                                <nowTsdt></nowTsdt>
                                <output></output>
                                <method>동시</method>
                                <zcode>11</zcode>
                                <zscode>11650</zscode>
                                <kind>B0</kind>
                                <kindDetail>B001</kindDetail>
                                <parkingFree>N</parkingFree>
                            </item>
                        </items>
                    </body>
                </response>
                """;

        EvApiResponse<ChargerInfoItem> response = parser.parseChargerInfo(xml);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getItemList()).hasSize(2);

        ChargerInfoItem first = response.getItemList().get(0);
        assertThat(first.getStatNm()).isEqualTo("테헤란로 공영주차장 충전소");
        assertThat(first.getStatId()).isEqualTo("ME110001");
        assertThat(first.getAddr()).isEqualTo("서울특별시 강남구 테헤란로 123");
        assertThat(first.getZcode()).isEqualTo("11");
        assertThat(first.getZscode()).isEqualTo("11680");
        assertThat(ChargerInfoItem.toBigDecimalOrNull(first.getLat())).isEqualByComparingTo(new BigDecimal("37.4980950"));
        assertThat(ChargerInfoItem.toBigDecimalOrNull(first.getLng())).isEqualByComparingTo(new BigDecimal("127.0276100"));
        assertThat(ChargerInfoItem.toBigDecimalOrNull(first.getOutput())).isEqualByComparingTo(new BigDecimal("100"));
        assertThat(ChargerInfoItem.toIntOrNull(first.getStat())).isEqualTo(2);
        assertThat(first.getParkingFree()).isEqualTo("Y");

        ChargerInfoItem second = response.getItemList().get(1);
        assertThat(second.getZcode()).isEqualTo("11");

        assertThat(ChargerInfoItem.toBigDecimalOrNull(second.getOutput())).isNull();
    }

    @Test
    @DisplayName("빈 XML 본문이나 깨진 XML이 전달되면 EvApiException을 발생시킨다")
    void parse_invalidOrBlankXml_throwsEvApiException() {

        assertThatThrownBy(() -> parser.parseChargerStatus("  "))
                .isInstanceOf(EvApiException.class);
        assertThatThrownBy(() -> parser.parseChargerInfo("<response><broken>"))
                .isInstanceOf(EvApiException.class);
    }
}
