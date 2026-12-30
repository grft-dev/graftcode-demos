# frozen_string_literal: true

# LoyaltyRewardsEngine
#
# A plain Ruby loyalty-points engine. It exposes exactly four public class
# methods to Graftcode Gateway; every helper stays a private class method and
# therefore never appears in Graftcode Vision.
#
# Hosted with:  gg . --runtime ruby
class LoyaltyRewardsEngine
  # NOTE: the two numeric rule constants are declared with `const_set` (not
  # `X = value`) and marked private. Graftcode's analyzer scans the source AST for
  # `CONST = <literal>` assignments and would surface those as static fields in
  # Vision; `const_set` keeps them internal, so the public surface stays exactly
  # the four methods.
  const_set(:POINT_VALUE, 0.01)      # Redeemable value of a single point.
  const_set(:MIN_REDEEM_POINTS, 100) # Minimum balance before redemption.
  private_constant :POINT_VALUE, :MIN_REDEEM_POINTS

  # Earn multiplier per tier (points awarded per unit of order amount).
  TIER_MULTIPLIERS = {
    "platinum" => 3.0,
    "gold" => 2.0,
    "silver" => 1.5,
    "bronze" => 1.0
  }.freeze

  # Lifetime points required to enter each tier (highest threshold first).
  TIER_THRESHOLDS = {
    "Platinum" => 20_000,
    "Gold" => 5_000,
    "Silver" => 1_000,
    "Bronze" => 0
  }.freeze

  # --- Public API: the four methods shown in Vision ---------------------------

  # Points earned for an order, scaled by the customer's tier.
  #
  # @param order_amount [Float] order total in currency units.
  # @param tier [String] tier name (case-insensitive; unknown tiers fall back to Bronze).
  # @return [Integer] whole points earned.
  def self.earn_points(order_amount, tier)
    (order_amount.to_f * multiplier_for(tier)).round
  end

  # Tier name for a lifetime point balance.
  #
  # @param lifetime_points [Integer] customer's lifetime point balance.
  # @return [String] tier name ("Bronze", "Silver", "Gold" or "Platinum").
  def self.tier_for(lifetime_points)
    TIER_THRESHOLDS.each do |name, floor|
      return name if lifetime_points.to_i >= floor
    end
    "Bronze"
  end

  # Currency value of a point balance, rounded to cents.
  #
  # @param points [Integer] point balance to convert.
  # @return [Float] redeemable currency value.
  def self.redeem_value(points)
    (points.to_i * POINT_VALUE).round(2)
  end

  # Whether a point balance can be applied to an order of the given amount.
  #
  # @param points [Integer] point balance to redeem.
  # @param order_amount [Float] order total in currency units.
  # @return [Boolean] true when the balance meets the minimum and its value fits the order.
  def self.redeemable?(points, order_amount)
    points.to_i >= MIN_REDEEM_POINTS && redeem_value(points) <= order_amount.to_f
  end

  # --- Helper: kept private so Vision shows only the four methods above --------
  #
  # NOTE: Graftcode's module analyzer reads the source AST and lists every
  # `def self.` class method regardless of visibility, so a plain
  # `private_class_method` would still surface here. Defining the helper
  # dynamically keeps it a real private class method while staying invisible to
  # that scan.
  define_singleton_method(:multiplier_for) do |tier|
    TIER_MULTIPLIERS.fetch(tier.to_s.downcase, TIER_MULTIPLIERS.fetch("bronze"))
  end
  private_class_method :multiplier_for
end
