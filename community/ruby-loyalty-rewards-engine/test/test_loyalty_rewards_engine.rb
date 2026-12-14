# frozen_string_literal: true

require "minitest/autorun"
require "loyalty_rewards_engine"

class LoyaltyRewardsEngineTest < Minitest::Test
  # --- earn_points(order_amount, tier) -> Integer -----------------------------

  def test_earn_points_bronze_returns_integer
    result = LoyaltyRewardsEngine.earn_points(100.0, "Bronze")
    assert_equal 100, result
    assert_kind_of Integer, result
  end

  def test_earn_points_scales_with_tier
    assert_equal 150, LoyaltyRewardsEngine.earn_points(100.0, "Silver")
    assert_equal 200, LoyaltyRewardsEngine.earn_points(100.0, "Gold")
    assert_equal 300, LoyaltyRewardsEngine.earn_points(100.0, "Platinum")
  end

  def test_earn_points_is_case_insensitive
    assert_equal 200, LoyaltyRewardsEngine.earn_points(100.0, "gold")
  end

  def test_earn_points_unknown_tier_falls_back_to_bronze
    assert_equal 100, LoyaltyRewardsEngine.earn_points(100.0, "diamond")
  end

  def test_earn_points_rounds_to_whole_points
    assert_equal 150, LoyaltyRewardsEngine.earn_points(99.99, "Silver")
  end

  # --- tier_for(lifetime_points) -> String ------------------------------------

  def test_tier_for_boundaries
    assert_equal "Bronze",   LoyaltyRewardsEngine.tier_for(0)
    assert_equal "Bronze",   LoyaltyRewardsEngine.tier_for(999)
    assert_equal "Silver",   LoyaltyRewardsEngine.tier_for(1_000)
    assert_equal "Silver",   LoyaltyRewardsEngine.tier_for(4_999)
    assert_equal "Gold",     LoyaltyRewardsEngine.tier_for(5_000)
    assert_equal "Gold",     LoyaltyRewardsEngine.tier_for(19_999)
    assert_equal "Platinum", LoyaltyRewardsEngine.tier_for(20_000)
    assert_equal "Platinum", LoyaltyRewardsEngine.tier_for(1_000_000)
  end

  def test_tier_for_returns_string
    assert_kind_of String, LoyaltyRewardsEngine.tier_for(1_000)
  end

  # --- redeem_value(points) -> Float ------------------------------------------

  def test_redeem_value
    assert_equal 0.0,   LoyaltyRewardsEngine.redeem_value(0)
    assert_equal 1.0,   LoyaltyRewardsEngine.redeem_value(100)
    assert_equal 2.5,   LoyaltyRewardsEngine.redeem_value(250)
    assert_equal 12.34, LoyaltyRewardsEngine.redeem_value(1_234)
  end

  def test_redeem_value_returns_float
    assert_kind_of Float, LoyaltyRewardsEngine.redeem_value(100)
  end

  # --- redeemable?(points, order_amount) -> Boolean ---------------------------

  def test_redeemable_true_when_balance_meets_minimum_and_fits_order
    assert_equal true, LoyaltyRewardsEngine.redeemable?(100, 50.0)
    assert_equal true, LoyaltyRewardsEngine.redeemable?(1_000, 100.0)
  end

  def test_redeemable_false_below_minimum_balance
    assert_equal false, LoyaltyRewardsEngine.redeemable?(99, 50.0)
  end

  def test_redeemable_false_when_value_exceeds_order
    assert_equal false, LoyaltyRewardsEngine.redeemable?(100, 0.5)
  end

  def test_redeemable_returns_boolean
    assert_kind_of TrueClass, LoyaltyRewardsEngine.redeemable?(100, 50.0)
    assert_kind_of FalseClass, LoyaltyRewardsEngine.redeemable?(0, 50.0)
  end

  # --- Surface: exactly four public methods, helper stays private -------------

  def test_exactly_four_public_class_methods_are_exposed
    assert_equal %i[earn_points redeem_value redeemable? tier_for],
                 LoyaltyRewardsEngine.singleton_methods(false).sort
  end

  def test_helper_is_not_public
    refute_respond_to LoyaltyRewardsEngine, :multiplier_for
  end
end
